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
import dev.ikm.tinkar.common.id.PublicId;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.common.util.uuid.UuidT5Generator;
import dev.ikm.tinkar.coordinate.Calculators;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.EntityService;
import dev.ikm.tinkar.entity.SemanticEntity;
import dev.ikm.tinkar.entity.SemanticEntityVersion;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.entity.transaction.StampedWriter;
import dev.ikm.tinkar.terms.ComponentWithNid;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.KernelConcept;
import dev.ikm.tinkar.terms.KernelPattern;
import dev.ikm.tinkar.terms.State;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The tray's rows, read from the real starter set: what a description and a dialect say, and
 * how a concept's changes nest. The starter set matters here: what a row says depends on how
 * the patterns define their fields (a dialect's acceptability is a field's purpose, not its
 * meaning), which a fixture written for the test would only repeat.
 */
class UnpublishedRowsTest {

    private static final File STARTER_DATA = new File("target/data/ike-starter-set-reasoned-pb.zip");
    /** Field index of a description's type in the description pattern. */
    private static final int DESCRIPTION_TYPE_FIELD = 3;
    private static final UUID NAMESPACE = UUID.fromString("5b2f9d18-74c3-5e6a-9d0b-1c8e4a7f3b26");

    private static ViewCalculator calculator;

    @BeforeAll
    static void loadStarterSet() throws Exception {
        assertTrue(STARTER_DATA.exists(), "Starter data must be at " + STARTER_DATA.getAbsolutePath());
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("unpublished-rows-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        assertTrue(new LoadEntitiesFromProtobufFile(STARTER_DATA).compute().getTotalCount() > 0);
        calculator = Calculators.View.Default();
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    @Test
    @DisplayName("A dialect row says its acceptability and dialect, over the description it extends")
    void dialectRowSaysAcceptabilityOverItsDescription() {
        SemanticEntity<?> description = descriptionOfType(KernelConcept.REGULAR_NAME_DESCRIPTION_TYPE);
        UnpublishedChange dialect = row(usDialectOf(description));

        assertTrue(dialect.title().matches("(Preferred|Acceptable) · US English dialect"), dialect.title());
        // The row says what the store calls the type: this concept's regular name is its long one.
        assertEquals("of “" + text(description) + "” · Regular name description type", dialect.subtitle());
    }

    @Test
    @DisplayName("A description row says its text over its type and language")
    void descriptionRowSaysItsTypeAndLanguage() {
        UnpublishedChange fullyQualified = row(descriptionOfType(KernelConcept.FULLY_QUALIFIED_NAME_DESCRIPTION_TYPE));

        assertEquals(text(descriptionOfType(KernelConcept.FULLY_QUALIFIED_NAME_DESCRIPTION_TYPE)), fullyQualified.title());
        assertEquals("Fully qualified name · English language", fullyQualified.subtitle());
    }

    @Test
    @DisplayName("A semantic with no text of its own is named by its pattern alone")
    void aSemanticWithoutTextIsNamedByItsPattern() {
        SemanticEntity<?> membership = EntityService.get()
                .semanticsForComponentOfPattern(KernelPattern.US_DIALECT_PATTERN.nid(),
                        KernelPattern.TINKAR_BASE_MODEL_COMPONENT_PATTERN.nid())
                .findFirst().orElseThrow();
        UnpublishedChange row = row(membership);

        assertTrue(row.untitled());
        assertNull(row.subtitle());
    }

    @Test
    @DisplayName("A concept heading holds its descriptions, each holding its dialects")
    void descriptionsNestUnderTheConceptAndDialectsUnderTheirDescription() {
        List<SemanticEntity<?>> descriptions = descriptions();
        List<UnpublishedChange> changes = new ArrayList<>();
        changes.add(row(concept()));
        for (SemanticEntity<?> description : descriptions) {
            changes.add(row(description));
            changes.add(row(usDialectOf(description)));
        }

        List<UnpublishedGroup> groups = UnpublishedGroup.groupsOf(changes, calculator);

        assertEquals(1, groups.size());
        UnpublishedGroup group = groups.getFirst();
        assertEquals(concept().nid(), group.nid());
        assertEquals(descriptions.size(), group.rows().size());
        for (UnpublishedChange description : group.rows()) {
            assertEquals(1, description.children().size(), description.title());
            assertEquals(KernelPattern.US_DIALECT_PATTERN.nid(),
                    ((SemanticEntity<?>) description.children().getFirst().entity()).patternNid());
        }
        assertEquals(changes.size(), group.changes().size());
        assertEquals(changes.size() - 1, group.semanticChanges().size());
        assertEquals(concept().nid(), group.changes().getFirst().nid(), "the concept's own change comes first");
    }

    @Test
    @DisplayName("A description changed on a published concept heads a row under the concept")
    void aPublishedConceptStillHeadsItsChanges() {
        SemanticEntity<?> description = descriptions().getFirst();

        List<UnpublishedGroup> groups = UnpublishedGroup.groupsOf(
                List.of(row(description), row(usDialectOf(description))), calculator);

        assertEquals(1, groups.size());
        UnpublishedGroup group = groups.getFirst();
        assertEquals(concept().nid(), group.nid());
        assertNull(group.kind(), "the concept itself has no change");
        assertEquals(1, group.rows().size());
        assertEquals(1, group.rows().getFirst().children().size());
        UnpublishedChange nested = group.rows().getFirst().children().getFirst();
        assertFalse(nested.showsSubtitle(), "the description is right above it");
        assertFalse(nested.untitled(), "it has a title of its own, not a muted one");
        assertTrue(group.rows().getFirst().showsSubtitle(), "a description keeps its type and language");
    }

    @Test
    @DisplayName("A dialect changed on a published description sits under the concept, saying which description")
    void aDialectOnAPublishedDescriptionClimbsToTheConcept() {
        SemanticEntity<?> description = descriptions().getFirst();
        UnpublishedChange dialect = row(usDialectOf(description));

        List<UnpublishedGroup> groups = UnpublishedGroup.groupsOf(List.of(dialect), calculator);

        assertEquals(1, groups.size());
        assertEquals(concept().nid(), groups.getFirst().nid());
        assertEquals(List.of(dialect.nid()), groups.getFirst().rows().stream().map(UnpublishedChange::nid).toList());
        assertTrue(dialect.subtitle().contains(text(description)), dialect.subtitle());
        assertTrue(groups.getFirst().rows().getFirst().showsSubtitle(), "with no description above it, it says which");
    }

    @Test
    @DisplayName("Two concepts stay two headings, whatever they are named")
    void twoConceptsStayTwoHeadings() {
        List<UnpublishedGroup> groups = UnpublishedGroup.groupsOf(List.of(row(concept()),
                row(EntityHandle.get(KernelConcept.DESCRIPTION_TYPE.nid()).orNull())), calculator);

        assertEquals(2, groups.size());
        assertFalse(groups.getFirst().nid() == groups.getLast().nid());
    }

    @Test
    @DisplayName("The many memberships of a new set are counted on the set's heading, with no row each")
    void theManyMembershipsOfANewSetAreCountedOnItsHeading() {
        List<Entity<?>> members = someConcepts(25);
        PublicId pattern = id("pattern of a new set");
        StampedWriter writer = writer("A new set", State.ACTIVE);
        writer.pattern(pattern, ConceptFacade.make(KernelConcept.ENGLISH_LANGUAGE.nid()),
                ConceptFacade.make(KernelConcept.DESCRIPTION_TYPE.nid()));
        writer.fullyQualifiedName(pattern, "A new set membership pattern");
        List<Entity<?>> written = new ArrayList<>();
        for (Entity<?> member : members) {
            written.add(entity(writer.semantic(id("new set: " + member.publicId().idString()), pattern, member.publicId())));
        }
        try {
            long patternNid = PrimitiveData.nid(pattern);
            written.addFirst(entity(patternNid));
            EntityService.get().semanticsForComponent(patternNid).forEach(written::add);

            List<UnpublishedChange> changes = UnpublishedChange.allOf(written, calculator);
            List<UnpublishedGroup> groups = UnpublishedGroup.groupsOf(changes, calculator);

            assertEquals(written.size(), changes.size(), "every component with an unpublished version is a change");
            assertEquals(25, changes.stream().filter(UnpublishedChange::counted).count());
            assertEquals(1, groups.size(), "one heading, the set's pattern, not one for each member");
            UnpublishedGroup group = groups.getFirst();
            assertEquals(patternNid, group.nid());
            assertEquals("A new set membership pattern", group.title());
            assertEquals(UnpublishedChange.Kind.NEW, group.kind());
            assertEquals("25 members added", group.says());
            assertTrue(group.rows().stream().noneMatch(UnpublishedChange::counted), "no membership has a row");
            assertFalse(group.rows().isEmpty(), "the pattern's name has one");
            assertEquals(written.size(), group.changes().size(), "publishing the heading publishes every membership");
            assertEquals(patternNid, group.changes().getFirst().nid(), "the pattern's own change comes first");
        } finally {
            writer.cancel();
        }
    }

    @Test
    @DisplayName("A set that is updated says how many members are added and how many retired")
    void anUpdatedSetSaysHowManyMembersAreAddedAndRetired() {
        List<Entity<?>> members = someConcepts(30);
        PublicId pattern = id("pattern of an updated set");
        StampedWriter published = writer("A set that has members", State.ACTIVE);
        published.pattern(pattern, ConceptFacade.make(KernelConcept.ENGLISH_LANGUAGE.nid()),
                ConceptFacade.make(KernelConcept.DESCRIPTION_TYPE.nid()));
        published.fullyQualifiedName(pattern, "An updated set membership pattern");
        for (Entity<?> member : members.subList(0, 8)) {
            published.semantic(id("updated set: " + member.publicId().idString()), pattern, member.publicId());
        }
        published.commit();
        long patternNid = PrimitiveData.nid(pattern);

        List<Entity<?>> written = new ArrayList<>();
        StampedWriter retire = writer("Members that leave", State.INACTIVE);
        StampedWriter add = writer("Members that join", State.ACTIVE);
        try {
            for (Entity<?> member : members.subList(0, 3)) {
                written.add(entity(retire.semantic(id("updated set: " + member.publicId().idString()), pattern,
                        member.publicId())));
            }
            for (Entity<?> member : members.subList(8, 30)) {
                written.add(entity(add.semantic(id("updated set: " + member.publicId().idString()), pattern,
                        member.publicId())));
            }

            List<UnpublishedGroup> groups = UnpublishedGroup.groupsOf(UnpublishedChange.allOf(written, calculator), calculator);

            assertEquals(1, groups.size());
            UnpublishedGroup group = groups.getFirst();
            assertEquals(patternNid, group.nid());
            assertNull(group.kind(), "the pattern itself has no change");
            assertEquals("22 members added · 3 retired", group.says());
            assertTrue(group.rows().isEmpty(), "nothing is listed under the heading");
            assertEquals(25, group.changes().size());
            assertEquals(25, group.semanticChanges().size());

            // Only members that leave: the heading says so in full.
            List<UnpublishedGroup> leaving = UnpublishedGroup.groupsOf(UnpublishedChange.allOf(
                    Stream.concat(written.subList(0, 1).stream(), written.subList(3, 25).stream())
                            .toList(), calculator), calculator);
            assertEquals("22 members added · 1 retired", leaving.getFirst().says());
        } finally {
            retire.cancel();
            add.cancel();
        }
    }

    @Test
    @DisplayName("A few memberships are listed as they always were, each under its member")
    void aFewMembershipsAreListedEachUnderItsMember() {
        List<Entity<?>> members = someConcepts(UnpublishedChange.MOST_MEMBERSHIPS_LISTED);
        PublicId pattern = id("pattern of a small set");
        StampedWriter writer = writer("A small set", State.ACTIVE);
        writer.pattern(pattern, ConceptFacade.make(KernelConcept.ENGLISH_LANGUAGE.nid()),
                ConceptFacade.make(KernelConcept.DESCRIPTION_TYPE.nid()));
        writer.fullyQualifiedName(pattern, "A small set membership pattern");
        List<Entity<?>> written = new ArrayList<>();
        try {
            for (Entity<?> member : members) {
                written.add(entity(writer.semantic(id("small set: " + member.publicId().idString()), pattern,
                        member.publicId())));
            }

            List<UnpublishedChange> changes = UnpublishedChange.allOf(written, calculator);
            List<UnpublishedGroup> groups = UnpublishedGroup.groupsOf(changes, calculator);

            assertTrue(changes.stream().noneMatch(UnpublishedChange::counted));
            assertEquals(members.size(), groups.size(), "a heading for each member");
            assertTrue(groups.stream().allMatch(group -> group.says() == null && group.rows().size() == 1));
            assertEquals(members.stream().map(member -> member.nid()).sorted().toList(),
                    groups.stream().map(UnpublishedGroup::nid).sorted().toList());
        } finally {
            writer.cancel();
        }
    }

    @Test
    @DisplayName("Semantics with fields are never counted, however many there are")
    void semanticsWithFieldsAreListedHoweverManyThereAre() {
        List<Entity<?>> descriptions = new ArrayList<>();
        for (Entity<?> concept : someConcepts(30)) {
            EntityService.get().semanticsForComponentOfPattern(concept.nid(), KernelPattern.DESCRIPTION_PATTERN.nid())
                    .findFirst().ifPresent(descriptions::add);
        }
        assertTrue(descriptions.size() > UnpublishedChange.MOST_MEMBERSHIPS_LISTED, "enough descriptions to count");

        assertTrue(UnpublishedChange.allOf(descriptions, calculator).stream().noneMatch(UnpublishedChange::counted),
                "a description says something of its own, and is listed");
    }

    /** The first concepts of the starter set, by nid: something for a set to have as members. */
    private static List<Entity<?>> someConcepts(int howMany) {
        List<Entity<?>> concepts = new ArrayList<>();
        EntityService.get().forEachConceptEntity(concept -> {
            synchronized (concepts) {
                concepts.add(concept);
            }
        });
        concepts.sort(Comparator.comparingLong(concept -> concept.nid()));
        assertTrue(concepts.size() >= howMany, "the starter set has that many concepts");
        return List.copyOf(concepts.subList(0, howMany));
    }

    private static PublicId id(String name) {
        return PublicIds.of(UuidT5Generator.get(NAMESPACE, "unpublished-rows:" + name));
    }

    private static Entity<?> entity(long nid) {
        return EntityHandle.get(nid).expectEntity();
    }

    private static StampedWriter writer(String name, State state) {
        return StampedWriter.open(name, state, ConceptFacade.make(KernelConcept.USER.nid()),
                ConceptFacade.make(KernelConcept.SOLOR_OVERLAY_MODULE.nid()),
                ConceptFacade.make(KernelConcept.DEVELOPMENT_PATH.nid()));
    }

    private static UnpublishedChange row(Entity<?> entity) {
        return UnpublishedChange.of(entity, calculator);
    }

    private static Entity<?> concept() {
        return EntityHandle.get(KernelConcept.ENGLISH_LANGUAGE.nid()).orNull();
    }

    private static List<SemanticEntity<?>> descriptions() {
        List<SemanticEntity<?>> descriptions = new ArrayList<>();
        EntityService.get().semanticsForComponentOfPattern(concept().nid(), KernelPattern.DESCRIPTION_PATTERN.nid())
                .forEach(descriptions::add);
        assertFalse(descriptions.isEmpty(), "English language must carry descriptions");
        return descriptions;
    }

    private static SemanticEntity<?> descriptionOfType(KernelConcept type) {
        return descriptions().stream()
                .filter(description -> version(description).fieldValues().get(DESCRIPTION_TYPE_FIELD)
                        instanceof ComponentWithNid value && value.nid() == type.nid())
                .findFirst().orElseThrow();
    }

    private static SemanticEntity<?> usDialectOf(SemanticEntity<?> description) {
        return EntityService.get()
                .semanticsForComponentOfPattern(description.nid(), KernelPattern.US_DIALECT_PATTERN.nid())
                .findFirst().orElseThrow();
    }

    private static String text(SemanticEntity<?> description) {
        return calculator.getTextFromSemanticVersion(version(description)).orElseThrow();
    }

    private static SemanticEntityVersion version(SemanticEntity<?> semantic) {
        return semantic.versions().getLast();
    }
}
