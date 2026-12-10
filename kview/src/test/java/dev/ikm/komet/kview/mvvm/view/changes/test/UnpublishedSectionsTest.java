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
package dev.ikm.komet.kview.mvvm.view.changes.test;

import dev.ikm.komet.kview.mvvm.view.changes.UnpublishedChange;
import dev.ikm.komet.kview.mvvm.view.changes.UnpublishedGroup;
import dev.ikm.komet.kview.mvvm.view.changes.UnpublishedModule;
import dev.ikm.komet.kview.mvvm.view.changes.UnpublishedSection;
import dev.ikm.tinkar.common.id.PublicId;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.coordinate.Calculators;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.ConceptRecord;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.StampEntity;
import dev.ikm.tinkar.entity.boundary.ModuleResidence;
import dev.ikm.tinkar.entity.boundary.Reach;
import dev.ikm.tinkar.entity.boundary.Residence;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.entity.transaction.StampedWriter;
import dev.ikm.tinkar.entity.transaction.Transaction;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.KernelConcept;
import dev.ikm.tinkar.terms.KernelPattern;
import dev.ikm.tinkar.terms.State;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The tray's sections, read from the real starter set: a change is listed under the reach of the
 * module it is written in. The starter set matters here, because the reach is read from it: a
 * module is shared, or local, by being a kind of the starter set's Shared module or Local module.
 * The modules written for the test are a document's own, each stating its parent as a document's
 * module does.
 */
class UnpublishedSectionsTest {

    private static final File STARTER_DATA = new File("target/data/ike-starter-set-reasoned-pb.zip");

    private static ViewCalculator calculator;
    /** A shared document's module: a kind of Shared module. */
    private static ConceptFacade sharedDocument;
    /** The module of a document opened from a file: a kind of File module, which is a kind of Local module. */
    private static ConceptFacade fileDocument;
    /** The module of a document kept only in the knowledge base: a kind of Local module. */
    private static ConceptFacade keptHereDocument;

    private final List<Transaction> transactions = new ArrayList<>();
    private final List<StampedWriter> writers = new ArrayList<>();

    @BeforeAll
    static void loadStarterSet() throws Exception {
        assertTrue(STARTER_DATA.exists(), "Starter data must be at " + STARTER_DATA.getAbsolutePath());
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("unpublished-sections-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        assertTrue(new LoadEntitiesFromProtobufFile(STARTER_DATA).compute().getTotalCount() > 0);
        calculator = Calculators.View.Default();
        ModuleResidence.clear();
        assertTrue(ModuleResidence.parentsPresent(), "the starter set has the Shared module and the Local module");
        sharedDocument = TrayTestModules.write("Team glossary", KernelConcept.SHARED_MODULE);
        fileDocument = TrayTestModules.write("notes/dupilumab.adoc", KernelConcept.FILE_MODULE);
        keptHereDocument = TrayTestModules.write("Draft findings", KernelConcept.LOCAL_MODULE);
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    /** Nothing a test wrote is left unpublished for the next. */
    @AfterEach
    void discardWhatWasWritten() {
        writers.forEach(StampedWriter::close);
        transactions.forEach(Transaction::cancel);
    }

    private Transaction transaction(String name) {
        Transaction transaction = new Transaction(name);
        transactions.add(transaction);
        return transaction;
    }

    /** A writer whose changes are written in a module and left unpublished. */
    private StampedWriter writer(ConceptFacade module) {
        StampedWriter writer = StampedWriter.open("written in " + module.description(), State.ACTIVE,
                KernelConcept.USER, module, KernelConcept.DEVELOPMENT_PATH);
        writers.add(writer);
        return writer;
    }

    /** A new concept with one unpublished version, written in a module. */
    private static long newConcept(Transaction transaction, ConceptFacade module) {
        StampEntity<?> stamp = transaction.getStamp(State.ACTIVE, KernelConcept.USER.nid(), module.nid(),
                KernelConcept.DEVELOPMENT_PATH.nid());
        ConceptRecord concept = ConceptRecord.build(UUID.randomUUID(), stamp.lastVersion());
        transaction.addComponent(concept);
        Entity.provider().putEntity(concept);
        return concept.nid();
    }

    private static UnpublishedChange row(long nid) {
        return UnpublishedChange.of(EntityHandle.get(nid).expectEntity(), calculator);
    }

    private static List<Reach> reaches(List<UnpublishedSection> sections) {
        return sections.stream().map(UnpublishedSection::reach).toList();
    }

    private static List<String> moduleNames(UnpublishedSection section) {
        return section.modules().stream().map(UnpublishedModule::title).toList();
    }

    private static List<Long> nids(List<UnpublishedChange> changes) {
        return changes.stream().map(UnpublishedChange::nid).toList();
    }

    private static UnpublishedGroup onlyGroup(UnpublishedSection section) {
        assertEquals(1, section.modules().size());
        assertEquals(1, section.modules().getFirst().groups().size());
        return section.groups().getFirst();
    }

    @Test
    @DisplayName("Changes are sectioned by the reach of the module each is written in: ubiquitous, then shared, then local")
    void changesAreSectionedByTheReachOfTheirModule() {
        Transaction transaction = transaction("changes of three reaches");
        long inOverlay = newConcept(transaction, KernelConcept.SOLOR_OVERLAY_MODULE);
        long inPrimordial = newConcept(transaction, KernelConcept.PRIMORDIAL_MODULE);
        long shared = newConcept(transaction, sharedDocument);
        long inFile = newConcept(transaction, fileDocument);
        long keptHere = newConcept(transaction, keptHereDocument);

        List<UnpublishedSection> sections = UnpublishedSection.sectionsOf(
                List.of(row(keptHere), row(inFile), row(shared), row(inPrimordial), row(inOverlay)), calculator);

        assertEquals(List.of(Reach.UBIQUITOUS, Reach.SHARED, Reach.LOCAL), reaches(sections));
        assertEquals(List.of("Ubiquitous", "Shared", "Local"), sections.stream().map(UnpublishedSection::title).toList());

        UnpublishedSection ubiquitous = sections.get(0);
        assertEquals(Set.of(KernelConcept.SOLOR_OVERLAY_MODULE.nid(), KernelConcept.PRIMORDIAL_MODULE.nid()),
                Set.copyOf(ubiquitous.modules().stream().map(UnpublishedModule::nid).toList()));
        assertEquals(moduleNames(ubiquitous).stream().sorted(String.CASE_INSENSITIVE_ORDER).toList(), moduleNames(ubiquitous),
                "a section's modules are by name");
        assertEquals(Set.of(inOverlay, inPrimordial), Set.copyOf(nids(ubiquitous.changes())));
        ubiquitous.modules().forEach(module -> assertEquals(Residence.UBIQUITOUS, module.residence(), module.title()));

        UnpublishedSection sharedSection = sections.get(1);
        assertEquals(List.of("Team glossary"), moduleNames(sharedSection), "a shared document's module is named as the document");
        assertEquals(Residence.SHARED, sharedSection.modules().getFirst().residence());
        assertEquals(List.of(shared), nids(sharedSection.changes()));

        UnpublishedSection local = sections.get(2);
        assertEquals(List.of("Draft findings", "notes/dupilumab.adoc"), moduleNames(local));
        assertEquals(Residence.LOCAL, local.modules().get(0).residence(), "a document kept only in the knowledge base");
        assertEquals(Residence.SAVED_IN_FILE, local.modules().get(1).residence(), "a document opened from a file");
        assertEquals(List.of(keptHere, inFile), nids(local.changes()));

        List<Long> listed = sections.stream().flatMap(section -> nids(section.changes()).stream()).toList();
        assertEquals(5, listed.size(), "every change is in one section, once");
        assertEquals(Set.of(inOverlay, inPrimordial, shared, inFile, keptHere), Set.copyOf(listed));
    }

    @Test
    @DisplayName("A section says who gets its changes, and whether they can be removed from other copies afterwards")
    void aSectionSaysWhoGetsItsChangesAndWhetherTheyCanBeRemoved() {
        Transaction transaction = transaction("changes of three reaches");
        List<UnpublishedSection> sections = UnpublishedSection.sectionsOf(List.of(
                row(newConcept(transaction, KernelConcept.SOLOR_OVERLAY_MODULE)),
                row(newConcept(transaction, sharedDocument)),
                row(newConcept(transaction, keptHereDocument))), calculator);

        // The words are settled: removed, not withdrawn or retracted, which keep the record.
        assertEquals(List.of(
                        "Goes to every copy and every release, permanently. It can be retired, never removed.",
                        "Goes to everyone who syncs. It can be removed from their copies later.",
                        "Stays in this copy."),
                sections.stream().map(UnpublishedSection::says).toList());
        assertTrue(sections.get(0).explanation().contains("It is never removed."), sections.get(0).explanation());
        assertTrue(sections.get(1).explanation().contains("Make Local…")
                && sections.get(1).explanation().contains("Delete Document…"), sections.get(1).explanation());
        // Nothing is kept for an administrator: Komet has no such role, and anyone who syncs can remove.
        sections.forEach(section -> assertTrue(!(section.says() + section.explanation()).toLowerCase().contains("administrator"),
                section.title()));
    }

    @Test
    @DisplayName("A reach with no changes has no section")
    void aReachWithNoChangesHasNoSection() {
        Transaction transaction = transaction("local changes alone");
        long keptHere = newConcept(transaction, keptHereDocument);

        assertEquals(List.of(Reach.LOCAL), reaches(UnpublishedSection.sectionsOf(List.of(row(keptHere)), calculator)));
        assertTrue(UnpublishedSection.sectionsOf(List.of(), calculator).isEmpty());
    }

    @Test
    @DisplayName("A component with changes written in two modules heads a group under each, with the changes written there")
    void aComponentWithChangesInTwoModulesHeadsAGroupUnderEach() {
        // A concept written in the knowledge base, which a document then gives a name of its own.
        PublicId id = PublicIds.newRandom();
        long concept = writer(KernelConcept.SOLOR_OVERLAY_MODULE).concept(id);
        long name = writer(keptHereDocument).semantic(PublicIds.newRandom(), KernelPattern.DESCRIPTION_PATTERN.publicId(), id,
                KernelConcept.ENGLISH_LANGUAGE, "Dupilumab responder", KernelConcept.DESCRIPTION_NOT_CASE_SENSITIVE,
                KernelConcept.REGULAR_NAME_DESCRIPTION_TYPE);

        List<UnpublishedSection> sections = UnpublishedSection.sectionsOf(List.of(row(name), row(concept)), calculator);

        assertEquals(List.of(Reach.UBIQUITOUS, Reach.LOCAL), reaches(sections));
        UnpublishedGroup written = onlyGroup(sections.get(0));
        UnpublishedGroup named = onlyGroup(sections.get(1));
        assertEquals(concept, written.nid());
        assertEquals(concept, named.nid(), "the concept heads the group of the name the document gave it");
        assertEquals(UnpublishedChange.Kind.NEW, written.kind());
        assertNull(named.kind(), "the concept's own change is not written in the document's module");
        assertEquals(List.of(concept), nids(written.changes()));
        assertEquals(List.of(name), nids(named.changes()));
    }

    @Test
    @DisplayName("A published component edited in another module is listed under the module of its unpublished version")
    void aChangeIsListedUnderTheModuleOfItsUnpublishedVersion() {
        Transaction published = new Transaction("published before");
        long nid = newConcept(published, KernelConcept.PRIMORDIAL_MODULE);
        published.commit();

        Transaction transaction = transaction("retired in a document");
        ConceptRecord before = (ConceptRecord) EntityHandle.get(nid).expectEntity();
        StampEntity<?> stamp = transaction.getStamp(State.INACTIVE, KernelConcept.USER.nid(), keptHereDocument.nid(),
                KernelConcept.DEVELOPMENT_PATH.nid());
        ConceptRecord edited = before.with(before.versions().getFirst().withStampNid(stamp.nid())).build();
        transaction.addComponent(edited);
        Entity.provider().putEntity(edited);

        UnpublishedChange change = row(nid);

        assertEquals(keptHereDocument.nid(), UnpublishedSection.moduleOf(change),
                "the module it was published in before is not where this change goes");
        assertEquals(List.of(Reach.LOCAL), reaches(UnpublishedSection.sectionsOf(List.of(change), calculator)));
    }
}
