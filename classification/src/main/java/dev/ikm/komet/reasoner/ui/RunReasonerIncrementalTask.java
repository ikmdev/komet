
/*
 * Copyright © 2015 Integrated Knowledge Management (support@ikm.dev)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package dev.ikm.komet.reasoner.ui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.ikm.komet.framework.EditedConceptTracker;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.coordinate.stamp.calculator.Latest;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.EntityService;
import dev.ikm.tinkar.entity.SemanticEntityVersion;
import dev.ikm.tinkar.entity.graph.DiTreeEntity;
import dev.ikm.tinkar.entity.graph.EntityVertex;
import dev.ikm.tinkar.entity.graph.adaptor.axiom.LogicalAxiomSemantic;
import dev.ikm.tinkar.reasoner.service.ClassifierResults;
import dev.ikm.tinkar.reasoner.service.ReasonerService;
import dev.ikm.tinkar.reasoner.service.UnsupportedReasonerProcessIncremental;
import org.eclipse.collections.api.set.primitive.LongSet;

/**
 * Gives the reasoner only the stated definitions edited since its last run, and classifies
 * incrementally: {@link ReasonerService#processIncremental} hands them to ELK, which updates its
 * classification for what they touch. The step that classifies the whole ontology afresh is left
 * out ({@link #computeInferences(int)}); the necessary normal form and the results follow as in
 * a full run (KEC, 2026-12-14; IKE-Network/ike-issues#1478). The write compares only the
 * concepts whose results can differ from what the view reads, told which results were written
 * elsewhere since the last run.
 *
 * <p>The full reasoner runs instead when no model is held yet, when there are no edits, when
 * something was loaded in bulk since the last run (which entities it changed is not told), when
 * an edit retires a stated definition, touches a role's, or is one of a concept's two or more
 * stated definitions (the incremental path takes none of these), or when the reasoner refuses
 * the edits.
 */
public class RunReasonerIncrementalTask extends RunReasonerTaskBase {

	private static final Logger LOG = LoggerFactory.getLogger(RunReasonerIncrementalTask.class);

	public RunReasonerIncrementalTask(ReasonerService reasonerService,
	                                  Consumer<ClassifierResults> classifierResultsConsumer) {
		super(reasonerService, classifierResultsConsumer);
	}

	@Override
	protected ReasonerService compute() throws Exception {
		LOG.info("========================================");
		LOG.info("STARTING INCREMENTAL REASONER TASK");
		LOG.info("========================================");

		EditedConceptTracker.ensureSubscribed();
		EditedConceptTracker.addEditsFromChanges(reasonerService.getViewCalculator());

		if (!reasonerService.isIncrementalReady()) {
			updateMessage("Incremental reasoner not ready; running full reasoner");
			LOG.warn("*** Incremental reasoner NOT READY - falling back to FULL reasoner ***");
			return new RunReasonerFullTask(reasonerService, classifierResultsConsumer).compute();
		}

		if (EditedConceptTracker.bulkChangeSeen()) {
			updateMessage("Something was loaded in bulk since the reasoner last ran; running full reasoner");
			LOG.info("*** BULK CHANGE SINCE THE LAST RUN - falling back to FULL reasoner ***");
			return new RunReasonerFullTask(reasonerService, classifierResultsConsumer).compute();
		}

		int editCount = EditedConceptTracker.getEdits().size();
		if (editCount == 0) {
			updateMessage("No incremental edits found; running full reasoner");
			LOG.warn("*** NO EDITS FOUND - falling back to FULL reasoner ***");
			return new RunReasonerFullTask(reasonerService, classifierResultsConsumer).compute();
		}

		String needsFull = needsFullReasoner(EditedConceptTracker.getEdits(), reasonerService.getViewCalculator(),
				reasonerService.getStatedAxiomPattern().nid());
		if (needsFull != null) {
			updateMessage(needsFull + "; running full reasoner");
			return new RunReasonerFullTask(reasonerService, classifierResultsConsumer).compute();
		}

		LOG.info("Proceeding with incremental reasoning for {} edits", editCount);
		try {
			return super.compute();
		} catch (UnsupportedReasonerProcessIncremental refused) {
			// Thrown by processIncremental in loadData, before anything is written; the edits are
			// still tracked, and the full run reads every stated definition afresh.
			updateMessage("The reasoner refused the edits incrementally (" + refused.getMessage()
					+ "); running full reasoner");
			return new RunReasonerFullTask(reasonerService, classifierResultsConsumer).compute();
		}
	}

	/**
	 * Nothing more to compute: {@link #loadData(int)} classified the edits incrementally. The base
	 * task's step builds a new ELK reasoner and classifies the whole ontology again, which gives
	 * the same classification and costs as much as a full run.
	 */
	@Override
	protected void computeInferences(int workDone) {
		updateMessage("Step " + workDone + ": Inferences computed incrementally with the edits");
		updateProgress(workDone);
	}

	/**
	 * Why the edits need the full reasoner, or null when the incremental path takes them. The
	 * incremental path reads a retired definition as if it were still active; does not take a
	 * change to a role; and replaces all of a concept's definitions with the one edited, where a
	 * full run reads every one of them.
	 *
	 * @param edits         the edited stated definitions, as the view reads them
	 * @param view          the view the reasoner reads under
	 * @param statedPattern the stated axioms pattern the reasoner reads
	 */
	static String needsFullReasoner(Collection<SemanticEntityVersion> edits, ViewCalculator view, long statedPattern) {
		for (SemanticEntityVersion edit : edits) {
			long concept = edit.referencedComponentNid();
			if (!edit.active()) {
				return "A stated definition was retired (" + PrimitiveData.text(concept) + ")";
			}
			for (Object version : edit.entity().versions()) {
				if (version instanceof SemanticEntityVersion stated && statesARole(stated)) {
					return "A role's definition was edited (" + PrimitiveData.text(concept) + ")";
				}
			}
			long active = EntityService.get().semanticsForComponentOfPattern(concept, statedPattern)
					.filter(definition -> {
						Latest<SemanticEntityVersion> latest = view.latest(definition.nid());
						return latest.isPresent() && latest.get().active();
					})
					.count();
			if (active > 1) {
				return "A concept with " + active + " stated definitions was edited (" + PrimitiveData.text(concept) + ")";
			}
		}
		return null;
	}

	/** Whether a stated definition states a property set, which makes its concept a role. */
	static boolean statesARole(SemanticEntityVersion stated) {
		if (stated.fieldValues().isEmpty() || !(stated.fieldValues().getFirst() instanceof DiTreeEntity definition)) {
			return false;
		}
		for (EntityVertex set : definition.successors(definition.root())) {
			LogicalAxiomSemantic meaning = LogicalAxiomSemantic.get(set.getMeaningNid());
			if (meaning == LogicalAxiomSemantic.PROPERTY_SET || meaning == LogicalAxiomSemantic.DATA_PROPERTY_SET
					|| meaning == LogicalAxiomSemantic.INTERVAL_PROPERTY_SET) {
				return true;
			}
		}
		return false;
	}

	private final boolean logParents = false;

	/** The concepts whose results were written since the last run, as the tracker found them. */
	private LongSet writtenElsewhere;

	@Override
	protected LongSet resultsWrittenElsewhere() {
		return writtenElsewhere;
	}

	protected void loadData(int workDone) throws Exception {
		updateMessage("Step " + workDone + ": Applying incremental edits to reasoner");
		List<SemanticEntityVersion> updates = new ArrayList<>(EditedConceptTracker.getEdits());
		reasonerService.processIncremental(List.of(), updates, this);
		updateProgress(workDone);
		writtenElsewhere = EditedConceptTracker.getResultsChanged();

		LOG.info("Incremental update applied for {} edits - resetting EditedConceptTracker", updates.size());
		EditedConceptTracker.removeEdits();
		EditedConceptTracker.ensureSubscribed();
	}

	private void logParents() {
		LOG.info(">>>>>");
		for (SemanticEntityVersion edit : EditedConceptTracker.getEdits()) {
			long editNid = edit.referencedComponentNid();
			LOG.info("Con: " + editNid + " " + PrimitiveData.text(editNid));
			reasonerService.getParents(editNid).forEach(parent -> {
				LOG.info("Parent: " + parent + " " + PrimitiveData.text(parent));
			});
		}
		LOG.info(">>>>>");
	}

}