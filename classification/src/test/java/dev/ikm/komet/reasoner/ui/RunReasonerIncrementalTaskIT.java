package dev.ikm.komet.reasoner.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;

import org.eclipse.collections.api.factory.Lists;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import dev.ikm.komet.framework.EditedConceptTracker;
import dev.ikm.tinkar.common.id.PublicId;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.TrackingListener;
import dev.ikm.tinkar.common.util.uuid.UuidT5Generator;
import dev.ikm.tinkar.coordinate.Calculators;
import dev.ikm.tinkar.coordinate.stamp.calculator.Latest;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.EntityService;
import dev.ikm.tinkar.entity.SemanticEntityVersion;
import dev.ikm.tinkar.entity.builder.ActiveStamp;
import dev.ikm.tinkar.entity.builder.InactiveStamp;
import dev.ikm.tinkar.entity.builder.Stamp;
import dev.ikm.tinkar.entity.graph.DiTreeEntity;
import dev.ikm.tinkar.entity.graph.adaptor.axiom.LogicalAxiom;
import dev.ikm.tinkar.entity.graph.adaptor.axiom.LogicalExpressionBuilder;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.importer.StoreWriter;
import dev.ikm.tinkar.reasoner.elksnomed.ElkSnomedReasonerService;
import dev.ikm.tinkar.reasoner.service.ClassifierResults;
import dev.ikm.tinkar.reasoner.service.ReasonerService;
import dev.ikm.tinkar.terms.EntityProxy;
import dev.ikm.tinkar.terms.KernelConcept;
import dev.ikm.tinkar.terms.KernelPattern;

/**
 * The incremental reasoner task classifies the edits incrementally and leaves out the full
 * classification the base task would run after them (KEC, 2026-12-14): a fresh reasoner that
 * reads every stated definition afterwards agrees with it, and so writes nothing. A retirement
 * goes to the full reasoner instead, as do a role's definition and a concept's second one.
 *
 * <p>The store is the reasoned IKE starter set, in memory. Each test runs the full reasoner first,
 * states its edits on the development path, and gives the task the edited definitions as Komet's
 * edit tracker would.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RunReasonerIncrementalTaskIT {

	private static final File PB_STARTER_DATA = new File("target/data/ike-starter-set-reasoned-pb.zip");
	private static final UUID NAMESPACE = UUID.fromString("5b0e7c3a-2f6d-5a41-9e8b-c4d17f2a6e90");

	private StoreWriter writer;
	private long editTime = System.currentTimeMillis();

	@BeforeAll
	void startStore() throws InterruptedException {
		startHeadlessToolkit();
		assertTrue(PB_STARTER_DATA.exists(), "Starter data must be present at " + PB_STARTER_DATA.getAbsolutePath()
				+ " (copied by maven-dependency-plugin in process-test-resources).");
		CachingService.clearAll();
		PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
		PrimitiveData.start();
		new LoadEntitiesFromProtobufFile(PB_STARTER_DATA).compute();
		writer = new StoreWriter(Calculators.Stamp.DevelopmentLatest());
	}

	@AfterAll
	void stopStore() {
		PrimitiveData.stop();
	}

	@Test
	@DisplayName("Edits are classified incrementally, with no full classification after, and a fresh reasoner agrees")
	void editsAreClassifiedIncrementally() throws Exception {
		PublicId moving = id("Moving concept");
		Stamp first = nextStamp();
		writer.concept(first, moving);
		writer.statedParent(first, moving, KernelConcept.ROOT_VERTEX.publicId());
		ReasonerService held = fullRun();

		PublicId parent = id("Incremental parent");
		PublicId child = id("Incremental child");
		Stamp stamp = nextStamp();
		writer.concept(stamp, parent);
		writer.concept(stamp, child);
		track(writer.statedParent(stamp, parent, KernelConcept.ROOT_VERTEX.publicId()));
		track(writer.statedParent(stamp, child, parent));
		// A concept the full run classified moves under the new one: a new version of its one definition.
		track(writer.statedParent(stamp, moving, parent));

		List<String> messages = run(new RunReasonerIncrementalTask(held, _ -> { }));
		assertTrue(messages.stream().anyMatch(message -> message.contains("Inferences computed incrementally")),
				"the incremental step: " + messages);
		assertFalse(messages.stream().anyMatch(message -> message.contains("Computing inferences")),
				"no full classification: " + messages);
		assertFalse(messages.stream().anyMatch(message -> message.contains("running full reasoner")), messages.toString());

		assertEquals(List.of(nid(parent)), parents(held, child));
		assertEquals(List.of(nid(parent)), parents(held, moving));
		assertEquals(List.of(KernelConcept.ROOT_VERTEX.nid()), parents(held, parent));
		long generated = ((ElkSnomedReasonerService) held).normalFormsGenerated();
		assertEquals(3, generated, "the normal forms of the three edited concepts alone, of "
				+ held.getReasonerConceptSet().size());
		// The three, the root (the new parent's parent) and the moving concept's old parent, the root.
		long compared = ((ElkSnomedReasonerService) held).resultsCompared();
		assertTrue(compared <= 4, "the results of the concepts the edits reached alone, of "
				+ held.getReasonerConceptSet().size() + ": " + compared);

		ReasonerService fresh = new ElkSnomedReasonerService();
		ClassifierResults afresh = fullRun(fresh);
		for (PublicId concept : List.of(parent, child, moving)) {
			assertEquals(parents(fresh, concept), parents(held, concept), "parents of " + PrimitiveData.text(nid(concept)));
			assertEquals(fresh.getChildren(nid(concept)), held.getChildren(nid(concept)),
					"children of " + PrimitiveData.text(nid(concept)));
		}
		// The writer compares each necessary normal form with the inferred definition stored, so this
		// is where the normal forms are compared.
		assertEquals(0, afresh.getConceptsWithInferredChanges().size(),
				"a fresh reasoner writes no inferred definition the incremental run did not");
		assertEquals(0, afresh.getConceptsWithNavigationChanges().size(),
				"nor any inferred navigation");
	}

	@Test
	@DisplayName("A retired definition goes to the full reasoner, which then agrees with a fresh one")
	void aRetirementGoesToTheFullReasoner() throws Exception {
		ReasonerService held = fullRun();
		PublicId retiring = id("Retiring concept");
		Stamp stamp = nextStamp();
		writer.concept(stamp, retiring);
		long definition = writer.statedParent(stamp, retiring, KernelConcept.ROOT_VERTEX.publicId());
		held = fullRun();

		Stamp retired = new InactiveStamp(nextTime(), KernelConcept.USER, KernelConcept.SOLOR_OVERLAY_MODULE,
				KernelConcept.DEVELOPMENT_PATH);
		writer.statedParent(retired, retiring, KernelConcept.ROOT_VERTEX.publicId());
		SemanticEntityVersion version = track(definition);
		assertFalse(version.active());
		assertNotNull(needsFullReasoner(version));

		List<String> messages = run(new RunReasonerIncrementalTask(held, _ -> { }));
		assertTrue(messages.stream().anyMatch(message -> message.startsWith("A stated definition was retired")
				&& message.endsWith("running full reasoner")), messages.toString());

		ClassifierResults afresh = fullRun(new ElkSnomedReasonerService());
		assertEquals(0, afresh.getConceptsWithInferredChanges().size(), "the full run wrote the retirement");
		assertEquals(0, afresh.getConceptsWithNavigationChanges().size());
	}

	@Test
	@DisplayName("A role's definition goes to the full reasoner; a concept's goes to the incremental one")
	void aRoleGoesToTheFullReasoner() {
		ViewCalculator view = Calculators.View.Default();
		List<SemanticEntityVersion> roles = new ArrayList<>();
		List<SemanticEntityVersion> concepts = new ArrayList<>();
		view.forEachSemanticVersionOfPattern(KernelPattern.EL_PLUS_PLUS_STATED_AXIOMS_PATTERN.nid(), (version, _) -> {
			if (version.active()) {
				(RunReasonerIncrementalTask.statesARole(version) ? roles : concepts).add(version);
			}
		});
		assertFalse(roles.isEmpty(), "the starter set states roles");
		assertTrue(needsFullReasoner(roles.getFirst()).startsWith("A role's definition was edited"));
		SemanticEntityVersion concept = concepts.stream()
				.filter(version -> version.referencedComponentNid() == KernelConcept.MASTER_PATH.nid())
				.findFirst().orElseThrow();
		assertNull(needsFullReasoner(concept), "Master path's one stated definition (no test edits it)");
	}

	@Test
	@DisplayName("A concept with a second stated definition goes to the full reasoner, which reads both")
	void aSecondDefinitionGoesToTheFullReasoner() throws Exception {
		PublicId twice = id("Twice-defined concept");
		Stamp first = nextStamp();
		writer.concept(first, twice);
		writer.statedParent(first, twice, KernelConcept.ROOT_VERTEX.publicId());
		ReasonerService held = fullRun();

		// The writer gives the starter set's Sandbox path a stated definition of its own, beside the
		// one the starter set states: a full run reads both.
		SemanticEntityVersion second = track(writer.statedParent(nextStamp(), KernelConcept.SANDBOX_PATH.publicId(), twice));
		assertTrue(needsFullReasoner(second).startsWith("A concept with 2 stated definitions was edited"),
				needsFullReasoner(second));

		List<String> messages = run(new RunReasonerIncrementalTask(held, _ -> { }));
		assertTrue(messages.stream().anyMatch(message -> message.startsWith("A concept with 2 stated definitions")
				&& message.endsWith("running full reasoner")), messages.toString());
		assertEquals(2, parents(held, KernelConcept.SANDBOX_PATH.publicId()).size(), "both definitions' parents");

		ClassifierResults afresh = fullRun(new ElkSnomedReasonerService());
		assertEquals(0, afresh.getConceptsWithInferredChanges().size());
		assertEquals(0, afresh.getConceptsWithNavigationChanges().size());
	}

	@Test
	@DisplayName("A definition that uses a role no definition used before is classified, and a fresh reasoner agrees")
	void aRoleUsedForTheFirstTime() throws Exception {
		PublicId role = id("Role first used in an edit");
		PublicId filler = id("Filler of the new role");
		PublicId user = id("Concept that uses the new role");
		Stamp first = nextStamp();
		writer.concept(first, role);
		writer.statedParent(first, role, KernelConcept.ROOT_VERTEX.publicId());
		writer.concept(first, filler);
		writer.statedParent(first, filler, KernelConcept.ROOT_VERTEX.publicId());
		ReasonerService held = fullRun();

		// Pizza at 2025-06-27T13:30: the role is a concept the model has, but no definition named it
		// as a role, so the reasoner has no role type for it until this edit. Two of its roles, so the
		// normal form compares them.
		Stamp stamp = nextStamp();
		writer.concept(stamp, user);
		track(statedWithRoles(stamp, user, role, List.of(KernelConcept.ROOT_VERTEX.publicId(), filler)));

		List<String> messages = run(new RunReasonerIncrementalTask(held, _ -> { }));
		assertTrue(messages.stream().anyMatch(message -> message.contains("Inferences computed incrementally")),
				"the incremental step: " + messages);
		assertEquals(List.of(KernelConcept.ROOT_VERTEX.nid()), parents(held, user));

		ClassifierResults afresh = fullRun(new ElkSnomedReasonerService());
		assertEquals(0, afresh.getConceptsWithInferredChanges().size(),
				"a fresh reasoner writes no inferred definition the incremental run did not");
		assertEquals(0, afresh.getConceptsWithNavigationChanges().size(), "nor any inferred navigation");
	}

	/** States a concept to be a kind of the root with a role of one type to each filler. */
	private long statedWithRoles(Stamp stamp, PublicId conceptId, PublicId roleType, List<PublicId> fillers) {
		UUID conceptUuid = conceptId.leastUuid();
		int[] ordinal = {0};
		LogicalExpressionBuilder builder = new LogicalExpressionBuilder(
				UuidT5Generator.get(conceptUuid, "definition root"),
				() -> UuidT5Generator.get(conceptUuid, "axiom vertex " + ordinal[0]++));
		List<LogicalAxiom.Atom> atoms = new ArrayList<>();
		atoms.add(builder.ConceptAxiom(KernelConcept.ROOT_VERTEX));
		EntityProxy.Concept type = EntityProxy.Concept.make(nid(roleType));
		for (PublicId filler : fillers) {
			atoms.add(builder.SomeRole(type, builder.ConceptAxiom(EntityProxy.Concept.make(nid(filler)))));
		}
		builder.NecessarySet(builder.And(atoms.toArray(new LogicalAxiom.Atom[0])));
		DiTreeEntity tree = (DiTreeEntity) builder.build().sourceGraph();
		return writer.semantic(stamp, PublicIds.of(UuidT5Generator.get(conceptUuid, "stated axioms")),
				KernelPattern.EL_PLUS_PLUS_STATED_AXIOMS_PATTERN, nid(conceptId), Lists.immutable.of(tree));
	}

	private static String needsFullReasoner(SemanticEntityVersion edit) {
		return RunReasonerIncrementalTask.needsFullReasoner(List.of(edit), Calculators.View.Default(),
				KernelPattern.EL_PLUS_PLUS_STATED_AXIOMS_PATTERN.nid());
	}

	/**
	 * Starts JavaFX with no display: the reasoner tasks run their steps as JavaFX tasks. Monocle
	 * headless, as komet/knowledge-layout's tests select it.
	 */
	private static void startHeadlessToolkit() throws InterruptedException {
		System.setProperty("glass.platform", "Monocle");
		System.setProperty("monocle.platform", "Headless");
		System.setProperty("prism.order", "sw");
		System.setProperty("prism.text", "t2k");
		System.setProperty("java.awt.headless", "true");
		CountDownLatch started = new CountDownLatch(1);
		try {
			Platform.startup(started::countDown);
		} catch (IllegalStateException alreadyStarted) {
			started.countDown();
		}
		assertTrue(started.await(30, TimeUnit.SECONDS), "JavaFX started");
	}

	/** Runs the full reasoner, as Komet does, with a new service. */
	private ReasonerService fullRun() throws Exception {
		ReasonerService reasoner = new ElkSnomedReasonerService();
		fullRun(reasoner);
		return reasoner;
	}

	private ClassifierResults fullRun(ReasonerService reasoner) throws Exception {
		reasoner.init(Calculators.View.Default(), KernelPattern.EL_PLUS_PLUS_STATED_AXIOMS_PATTERN,
				KernelPattern.EL_PLUS_PLUS_INFERRED_AXIOMS_PATTERN);
		ClassifierResults[] results = new ClassifierResults[1];
		run(new RunReasonerFullTask(reasoner, written -> results[0] = written));
		return results[0];
	}

	private static List<String> run(RunReasonerTaskBase task) throws Exception {
		List<String> messages = new ArrayList<>();
		task.addListener(new TrackingListener<ReasonerService>() {
			@Override
			public void updateValue(ReasonerService result) {
			}

			@Override
			public void updateMessage(String message) {
				if (message != null) {
					messages.add(message);
				}
			}

			@Override
			public void updateTitle(String title) {
			}

			@Override
			public void updateProgress(double workDone, double max) {
			}
		});
		task.call();
		return messages;
	}

	/** Gives the edit tracker the version of a stated definition the view reads now. */
	private static SemanticEntityVersion track(long statedSemanticNid) {
		Latest<SemanticEntityVersion> latest = Calculators.View.Default().latest(statedSemanticNid);
		assertTrue(latest.isPresent(), "the edited definition is read");
		EditedConceptTracker.addEdit(latest.get());
		return latest.get();
	}

	private static List<Long> parents(ReasonerService reasoner, PublicId concept) {
		List<Long> parents = new ArrayList<>();
		reasoner.getParents(nid(concept)).forEach(parents::add);
		parents.sort(Long::compare);
		return parents;
	}

	private Stamp nextStamp() {
		return new ActiveStamp(nextTime(), KernelConcept.USER, KernelConcept.SOLOR_OVERLAY_MODULE,
				KernelConcept.DEVELOPMENT_PATH);
	}

	private long nextTime() {
		editTime += 1000;
		return editTime;
	}

	private static long nid(PublicId concept) {
		return EntityService.get().nidForPublicId(concept);
	}

	private static PublicId id(String name) {
		return PublicIds.of(UuidT5Generator.get(NAMESPACE, name));
	}
}
