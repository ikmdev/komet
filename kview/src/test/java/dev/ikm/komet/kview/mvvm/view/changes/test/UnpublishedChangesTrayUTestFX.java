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

import dev.ikm.komet.framework.controls.KonceptBadge;
import dev.ikm.komet.framework.view.ObservableViewNoOverride;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.controls.CommitCheck;
import dev.ikm.komet.kview.controls.UnsentChanges;
import dev.ikm.komet.kview.mvvm.view.changes.ChangeDiff;
import dev.ikm.komet.kview.mvvm.view.changes.UnpublishedChange;
import dev.ikm.komet.kview.mvvm.view.changes.UnpublishedChangesController;
import dev.ikm.komet.kview.mvvm.view.changes.UnpublishedGroup;
import dev.ikm.komet.kview.mvvm.view.changes.UnpublishedModule;
import dev.ikm.komet.kview.mvvm.view.changes.UnpublishedRow;
import dev.ikm.komet.kview.mvvm.view.changes.UnpublishedSection;
import dev.ikm.tinkar.common.alert.AlertCategory;
import dev.ikm.tinkar.common.alert.AlertObject;
import dev.ikm.tinkar.common.alert.AlertStreams;
import dev.ikm.tinkar.common.alert.AlertType;
import dev.ikm.tinkar.common.id.PublicId;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.common.util.broadcast.CommitBroadcaster;
import dev.ikm.tinkar.common.util.broadcast.Subscriber;
import dev.ikm.tinkar.coordinate.Coordinates;
import dev.ikm.tinkar.entity.ConceptEntity;
import dev.ikm.tinkar.entity.ConceptRecord;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.EntityService;
import dev.ikm.tinkar.entity.EntityVersion;
import dev.ikm.tinkar.entity.StampEntity;
import dev.ikm.tinkar.entity.boundary.ModuleResidence;
import dev.ikm.tinkar.entity.boundary.Reach;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.entity.transaction.StampedWriter;
import dev.ikm.tinkar.entity.transaction.Transaction;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.KernelConcept;
import dev.ikm.tinkar.terms.KernelPattern;
import dev.ikm.tinkar.terms.State;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.api.FxToolkit;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The unpublished-changes tray itself, loaded as the journal loads it, over changes written to the
 * store as a window writes them.
 *
 * <p>Publish all publishes each change in the module it is written in. Two concepts are written in
 * two modules, as a journal's window and a document each write theirs, on a path that is not the one
 * the tray publishes on, so the tray has every version to move. Before the tray kept the module,
 * both came out in the one module its footer had chosen.
 *
 * <p>The two are saved one straight after the other, and each asks the tray to refresh. The
 * refreshes are worked out on a pool and can finish out of order: before the tray kept to the one
 * asked for last ({@link dev.ikm.komet.kview.mvvm.view.changes.LatestRequest}), this test found it
 * listing the first change alone about one run in thirteen, and waiting there.
 *
 * <p>A row is drawn for a change that was discarded a moment before. The discard asks the tray to
 * refresh, and until that refresh shows, the list still has the row; drawn then, it reads the
 * name of a concept that has no versions left. The view calculator refused such a concept
 * ({@code No versions for: ConceptRecord}), and the failure came out of the list's layout, until
 * the calculator answered that such a concept has no latest version
 * (IKE-Network/ike-issues#1444). This test needs that answer.
 *
 * <p>The tray lists each change under its reach and the module it is written in, and a section's
 * or a module's menu ends just the changes under it. The shared and local modules are a document's
 * own, written as a document writes its module ({@link TrayTestModules}).
 *
 * <p>What was published but did not reach the IKE Service stays listed until it has. {@link Service}
 * plays the part of the plugin that sends it.
 */
@ExtendWith(ApplicationExtension.class)
class UnpublishedChangesTrayUTestFX {

    private static final File STARTER_DATA = new File("target/data/ike-starter-set-reasoned-pb.zip");

    private static final ConceptFacade ONE_MODULE = KernelConcept.SOLOR_OVERLAY_MODULE;
    private static final ConceptFacade ANOTHER_MODULE = KernelConcept.PRIMORDIAL_MODULE;
    private static final int WAIT_SECONDS = 30;

    /** A shared document's module, and the module of a document kept only in the knowledge base. */
    private static ConceptFacade sharedDocument;
    private static ConceptFacade keptHereDocument;
    /** The module of a document opened from a file, which is local too. */
    private static ConceptFacade fileDocument;

    /** The transactions a test opened; what is left in them is discarded when it ends. */
    private final List<Transaction> transactions = new ArrayList<>();

    private Stage stage;
    private Pane tray;
    private UnpublishedChangesController controller;

    @BeforeAll
    static void loadStarterSet() throws Exception {
        assertTrue(STARTER_DATA.exists(), "Starter data must be at " + STARTER_DATA.getAbsolutePath());
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("unpublished-tray-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        assertTrue(new LoadEntitiesFromProtobufFile(STARTER_DATA).compute().getTotalCount() > 0);
        ModuleResidence.clear();
        assertTrue(ModuleResidence.parentsPresent(), "the starter set has the Shared module and the Local module");
        sharedDocument = TrayTestModules.write("Team glossary", KernelConcept.SHARED_MODULE);
        keptHereDocument = TrayTestModules.write("Draft findings", KernelConcept.LOCAL_MODULE);
        fileDocument = TrayTestModules.write("notes/dupilumab.adoc", KernelConcept.FILE_MODULE);
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    @BeforeEach
    void showTray() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            this.stage = stage;
            controller = new UnpublishedChangesController(view(), UUID.randomUUID(), window -> { });
            FXMLLoader loader = new FXMLLoader(UnpublishedChangesController.class.getResource("unpublished-changes.fxml"));
            loader.setController(controller);
            try {
                tray = loader.load();
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            stage.setScene(new Scene(tray, 372, 700));
            stage.show();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @AfterEach
    void closeTray() throws Exception {
        FxToolkit.setupFixture(() -> {
            controller.shutdown();
            stage.close();
        });
        // Nothing a test wrote is left unpublished for the next.
        List<Transaction> open = new ArrayList<>();
        Transaction.activeTransactions().forEach(open::add);
        open.stream().filter(transactions::contains).forEach(Transaction::cancel);
    }

    private static ViewProperties view() {
        return new ObservableViewNoOverride(Coordinates.View.DefaultView(), "journal view")
                .makeOverridableViewProperties("journal");
    }

    private Transaction transaction(String name) {
        Transaction transaction = new Transaction(name);
        transactions.add(transaction);
        return transaction;
    }

    private static <T> T onFx(Callable<T> read) throws Exception {
        return FxToolkit.setupFixture(read);
    }

    private void await(String what, Callable<Boolean> reached) throws Exception {
        try {
            WaitForAsyncUtils.waitFor(WAIT_SECONDS, TimeUnit.SECONDS, () -> onFx(reached));
        } catch (java.util.concurrent.TimeoutException e) {
            throw new AssertionError("Waited " + WAIT_SECONDS + " s for " + what + "; the tray lists "
                    + onFx(() -> controller.changeCountProperty().get() + " under " + headings()), e);
        }
    }

    @SuppressWarnings("unchecked")
    private TreeView<UnpublishedRow> list() {
        return (TreeView<UnpublishedRow>) tray.lookup(".changes-tree-view");
    }

    /** The sections listed, top down. */
    private List<TreeItem<UnpublishedRow>> sections() {
        return list().getRoot().getChildren();
    }

    private TreeItem<UnpublishedRow> section(Reach reach) {
        return sections().stream()
                .filter(item -> ((UnpublishedSection) item.getValue()).reach() == reach)
                .findFirst().orElseThrow(() -> new AssertionError("No " + reach + " section under " + headings()));
    }

    /** The module headings listed, top down through every section. */
    private List<TreeItem<UnpublishedRow>> modules() {
        return sections().stream().flatMap(section -> section.getChildren().stream()).toList();
    }

    private Set<Long> moduleNids() {
        Set<Long> nids = new HashSet<>();
        modules().forEach(item -> nids.add(((UnpublishedModule) item.getValue()).nid()));
        return nids;
    }

    /** The component a module's one group is headed by. */
    private static long onlyComponent(TreeItem<UnpublishedRow> module) {
        assertEquals(1, module.getChildren().size(), module.getValue().title());
        return ((UnpublishedGroup) module.getChildren().getFirst().getValue()).nid();
    }

    /** What the tree's headings say, each section over its modules. */
    private List<String> headings() {
        List<String> said = new ArrayList<>();
        for (TreeItem<UnpublishedRow> section : sections()) {
            said.add(section.getValue().title());
            section.getChildren().forEach(module -> said.add("  " + module.getValue().title()));
        }
        return said;
    }

    /** How many rows the tree draws as one kind: {@code section-row}, {@code module-row}, {@code group-row}. */
    private long rowsDrawnAs(String kind) {
        tray.applyCss();
        tray.layout();
        return tray.lookupAll(".tree-cell").stream()
                .filter(cell -> cell.getPseudoClassStates().contains(PseudoClass.getPseudoClass(kind)))
                .count();
    }

    /**
     * Fires an item of a row's menu, as a click on the row's menu button and then on the item does.
     * The item is fired in a turn of its own: Discard asks first, and its question waits there for
     * an answer.
     *
     * @param row  which row: a section, or a module
     * @param item what the item's text starts with
     */
    private void fireMenuItem(Predicate<UnpublishedRow> row, String item) throws Exception {
        FxToolkit.setupFixture(() -> {
            tray.applyCss();
            tray.layout();
            TreeCell<?> cell = tray.lookupAll(".tree-cell").stream().map(node -> (TreeCell<?>) node)
                    .filter(drawn -> drawn.getItem() instanceof UnpublishedRow shown && row.test(shown))
                    .findFirst().orElseThrow(() -> new AssertionError("No such row is drawn under " + headings()));
            ((Button) cell.lookup(".row-menu-button")).fire();
        });
        WaitForAsyncUtils.waitForFxEvents();
        MenuItem found = onFx(() -> {
            ContextMenu menu = Window.getWindows().stream()
                    .filter(ContextMenu.class::isInstance).map(ContextMenu.class::cast)
                    .findFirst().orElseThrow(() -> new AssertionError("The row's menu did not open"));
            MenuItem wanted = menu.getItems().stream()
                    .filter(each -> each.isVisible() && each.getText() != null && each.getText().startsWith(item))
                    .findFirst().orElseThrow(() -> new AssertionError("No \"" + item + "\" among "
                            + menu.getItems().stream().map(MenuItem::getText).toList()));
            menu.hide();
            return wanted;
        });
        Platform.runLater(found::fire);
    }

    /** The question a Discard asks, while it waits for an answer. */
    private static DialogPane question() {
        return Window.getWindows().stream()
                .filter(window -> window.isShowing() && window.getScene() != null
                        && window.getScene().getRoot() instanceof DialogPane)
                .map(window -> (DialogPane) window.getScene().getRoot())
                .findFirst().orElse(null);
    }

    @SuppressWarnings("unchecked")
    private ComboBox<ConceptEntity<?>> path() {
        return (ComboBox<ConceptEntity<?>>) tray.lookup(".quiet-combo-box");
    }

    /** A new concept with one uncommitted version, written in a module on a path. */
    private static long newConcept(Transaction transaction, ConceptFacade module, ConceptFacade path) {
        StampEntity<?> stamp = transaction.getStamp(State.ACTIVE, KernelConcept.USER.nid(), module.nid(), path.nid());
        ConceptRecord concept = ConceptRecord.build(UUID.randomUUID(), stamp.lastVersion());
        transaction.addComponent(concept);
        Entity.provider().putEntity(concept);
        return concept.nid();
    }

    private static EntityVersion onlyVersion(long nid) {
        Entity<?> entity = EntityHandle.get(nid).expectEntity();
        assertEquals(1, entity.versions().size(), "publishing replaces a version and adds none");
        return entity.versions().getFirst();
    }

    @Test
    @DisplayName("Publish all publishes two changes written in two modules on the tray's path, each in its own module")
    void publishAllKeepsEachChangesModule() throws Exception {
        await("the tray's path", () -> path().getValue() != null);
        long publishedOn = onFx(() -> path().getValue().nid());
        ConceptFacade writtenOn = publishedOn == KernelConcept.MASTER_PATH.nid()
                ? KernelConcept.DEVELOPMENT_PATH : KernelConcept.MASTER_PATH;
        assertTrue(onFx(() -> sections().isEmpty()), "with nothing listed there is no section");

        Transaction transaction = transaction("two changes in two modules");
        long one = newConcept(transaction, ONE_MODULE, writtenOn);
        long another = newConcept(transaction, ANOTHER_MODULE, writtenOn);

        await("both changes to be listed, each under its module", () -> controller.changeCountProperty().get() == 2
                && moduleNids().equals(Set.of(ONE_MODULE.nid(), ANOTHER_MODULE.nid())));
        assertEquals(List.of("Ubiquitous"), onFx(() -> sections().stream().map(item -> item.getValue().title()).toList()),
                "both modules are in every copy of the knowledge base");

        FxToolkit.setupFixture(() -> ((Button) tray.lookup(".publish-all-button")).fire());
        await("the tray to be empty again", () -> controller.changeCountProperty().get() == 0);

        for (long nid : new long[]{one, another}) {
            assertFalse(onlyVersion(nid).uncommitted(), "published");
            assertEquals(publishedOn, onlyVersion(nid).stamp().pathNid(), "on the tray's path");
        }
        assertEquals(ONE_MODULE.nid(), onlyVersion(one).stamp().moduleNid());
        assertEquals(ANOTHER_MODULE.nid(), onlyVersion(another).stamp().moduleNid());
    }

    @Test
    @DisplayName("A set written with many members is one heading that says how many, and its Publish publishes every membership")
    void aSetOfManyMembersIsOneHeadingAndItsPublishPublishesEveryMembership() throws Exception {
        await("the tray's path", () -> path().getValue() != null);
        // Written on the tray's path, as a save writes it: the path the person edits on, which the view reads.
        long publishedOn = onFx(() -> path().getValue().nid());
        ConceptFacade writtenOn = ConceptFacade.make(publishedOn);
        List<Long> members = new ArrayList<>();
        EntityService.get().forEachConceptEntity(concept -> {
            synchronized (members) {
                members.add(concept.nid());
            }
        });
        members.sort(null);
        List<Long> sixty = members.subList(0, 60);

        // A set as a save of a specification's members writes it: a pattern with no fields, named,
        // and a semantic of it on each member, all in one transaction.
        PublicId pattern = PublicIds.of(UUID.randomUUID());
        StampedWriter writer = StampedWriter.open("Members of a large set", State.ACTIVE,
                ConceptFacade.make(KernelConcept.USER.nid()), ONE_MODULE, writtenOn);
        writer.pattern(pattern, ConceptFacade.make(KernelConcept.ENGLISH_LANGUAGE.nid()),
                ConceptFacade.make(KernelConcept.DESCRIPTION_TYPE.nid()));
        writer.fullyQualifiedName(pattern, "A large set membership pattern");
        List<Long> memberships = new ArrayList<>();
        for (long member : sixty) {
            memberships.add(writer.semantic(PublicIds.of(UUID.randomUUID()), pattern, PrimitiveData.publicId(member)));
        }
        long patternNid = PrimitiveData.nid(pattern);
        transactions.add(Transaction.forVersion(onlyVersion(patternNid)).orElseThrow());

        await("the set to be listed", () -> controller.changeCountProperty().get() >= 61 && modules().size() == 1
                && modules().getFirst().getChildren().size() == 1);
        UnpublishedGroup heading = onFx(() -> (UnpublishedGroup) modules().getFirst().getChildren().getFirst().getValue());
        assertEquals(patternNid, heading.nid(), "the one heading is the set's pattern, not a heading for each member");
        assertEquals("A large set membership pattern", heading.title());
        assertEquals("60 members added", heading.says());
        assertTrue(heading.rows().stream().noneMatch(row -> memberships.contains(row.nid())), "no membership has a row");
        assertEquals(1, onFx(() -> modules().getFirst().getChildren().getFirst().getChildren().size()),
                "under the heading is the pattern's name, and nothing for the members");
        // The heading's row says the count under the pattern's name.
        Label says = onFx(() -> {
            tray.applyCss();
            tray.layout();
            return tray.lookupAll(".tree-cell").stream().map(node -> (TreeCell<?>) node)
                    .filter(cell -> cell.getItem() instanceof UnpublishedGroup)
                    .map(cell -> (Label) cell.lookup(".change-subtitle")).findFirst().orElseThrow();
        });
        assertEquals("60 members added", onFx(says::getText));
        assertTrue(onFx(says::isVisible));

        fireMenuItem(row -> row instanceof UnpublishedGroup, "Publish this component");
        await("the tray to be empty again", () -> controller.changeCountProperty().get() == 0);

        assertFalse(onlyVersion(patternNid).uncommitted(), "the pattern is published");
        for (long membership : memberships) {
            EntityVersion version = onlyVersion(membership);
            assertFalse(version.uncommitted(), "every membership is published with the heading");
            assertEquals(publishedOn, version.stamp().pathNid(), "on the tray's path");
            assertEquals(ONE_MODULE.nid(), version.stamp().moduleNid(), "in the module it was written in");
        }
    }

    @Test
    @DisplayName("The row of a change discarded a moment before is drawn, and then leaves the list")
    void theRowOfAChangeJustDiscardedIsDrawn() throws Exception {
        await("the tray's path", () -> path().getValue() != null);
        Transaction transaction = transaction("a change to discard");
        long discarded = newConcept(transaction, ONE_MODULE, KernelConcept.DEVELOPMENT_PATH);
        await("the change to be listed", () -> controller.changeCountProperty().get() == 1);

        // In one turn of the FX thread, so the refresh the discard asks for cannot show in between:
        // the discard, then the list drawn anew with the row it still has.
        FxToolkit.setupFixture(() -> {
            transaction.cancel();
            TreeView<?> list = (TreeView<?>) tray.lookup(".tree-view");
            list.refresh();
            tray.applyCss();
            tray.layout();
        });

        assertTrue(EntityHandle.get(discarded).expectEntity().versions().isEmpty(),
                "the row was drawn for a concept with no versions left");
        await("the tray to be empty again", () -> controller.changeCountProperty().get() == 0);
    }

    @Test
    @DisplayName("Each change is listed under its reach and the module it is written in, a document's module by the document's name")
    void changesAreListedUnderTheirReachAndModule() throws Exception {
        await("the tray's path", () -> path().getValue() != null);
        Transaction transaction = transaction("changes of three reaches");
        long ubiquitous = newConcept(transaction, ONE_MODULE, KernelConcept.DEVELOPMENT_PATH);
        long shared = newConcept(transaction, sharedDocument, KernelConcept.DEVELOPMENT_PATH);
        long local = newConcept(transaction, keptHereDocument, KernelConcept.DEVELOPMENT_PATH);
        await("the three changes to be listed", () -> controller.changeCountProperty().get() == 3);

        List<String> said = onFx(this::headings);
        assertEquals(6, said.size(), said.toString());
        assertEquals("Ubiquitous", said.get(0));
        assertEquals(List.of("Shared", "  Team glossary", "Local", "  Draft findings"), said.subList(2, 6));
        assertEquals(ONE_MODULE.nid(), onFx(() -> ((UnpublishedModule) modules().getFirst().getValue()).nid()));
        assertEquals(List.of(ubiquitous, shared, local),
                onFx(() -> modules().stream().map(UnpublishedChangesTrayUTestFX::onlyComponent).toList()));

        // Every reach shows what is written in it; a component's own rows wait to be unfolded.
        assertTrue(onFx(() -> sections().stream().allMatch(TreeItem::isExpanded)));
        assertTrue(onFx(() -> modules().stream().allMatch(TreeItem::isExpanded)));
        assertTrue(onFx(() -> modules().stream().noneMatch(module -> module.getChildren().getFirst().isExpanded())));
        assertEquals(3, onFx(() -> rowsDrawnAs("section-row")));
        assertEquals(3, onFx(() -> rowsDrawnAs("module-row")));
        assertEquals(3, onFx(() -> rowsDrawnAs("group-row")));
    }

    @Test
    @DisplayName("A section's Publish publishes the changes of its reach, each in its module, and leaves the others")
    void aSectionsPublishPublishesItsChangesOnly() throws Exception {
        await("the tray's path", () -> path().getValue() != null);
        long publishedOn = onFx(() -> path().getValue().nid());
        long inKnowledgeBase = newConcept(transaction("a window's change"), ONE_MODULE, KernelConcept.DEVELOPMENT_PATH);
        Transaction document = transaction("two documents' changes");
        long one = newConcept(document, keptHereDocument, KernelConcept.DEVELOPMENT_PATH);
        long another = newConcept(document, fileDocument, KernelConcept.DEVELOPMENT_PATH);
        await("the three changes to be listed", () -> controller.changeCountProperty().get() == 3);

        fireMenuItem(row -> row instanceof UnpublishedSection section && section.reach() == Reach.LOCAL, "Publish the local changes");
        await("the local changes to leave the list", () -> controller.changeCountProperty().get() == 1);

        assertEquals(List.of("Ubiquitous"), onFx(() -> sections().stream().map(item -> item.getValue().title()).toList()));
        for (long nid : new long[]{one, another}) {
            assertFalse(onlyVersion(nid).uncommitted(), "published");
            assertEquals(publishedOn, onlyVersion(nid).stamp().pathNid(), "on the tray's path");
        }
        assertEquals(keptHereDocument.nid(), onlyVersion(one).stamp().moduleNid());
        assertEquals(fileDocument.nid(), onlyVersion(another).stamp().moduleNid());
        assertTrue(onlyVersion(inKnowledgeBase).uncommitted(), "what goes to every copy is still waiting");
    }

    @Test
    @DisplayName("A module's Discard asks first, naming the module and how many changes, and discards those alone")
    void aModulesDiscardAsksFirst() throws Exception {
        await("the tray's path", () -> path().getValue() != null);
        Transaction document = transaction("one document's changes");
        long one = newConcept(document, keptHereDocument, KernelConcept.DEVELOPMENT_PATH);
        long another = newConcept(document, keptHereDocument, KernelConcept.DEVELOPMENT_PATH);
        long kept = newConcept(transaction("another document's change"), fileDocument, KernelConcept.DEVELOPMENT_PATH);
        await("the three changes to be listed", () -> controller.changeCountProperty().get() == 3);

        fireMenuItem(row -> row instanceof UnpublishedModule module && module.nid() == keptHereDocument.nid(),
                "Discard this module");
        await("the question", () -> question() != null);
        assertEquals("Discard 2 unpublished changes written in Draft findings? The edits are lost and cannot be recovered.",
                onFx(() -> question().getContentText()));
        assertEquals(3, onFx(() -> controller.changeCountProperty().get()), "nothing is discarded before the answer");

        FxToolkit.setupFixture(() -> ((Button) question().lookupButton(ButtonType.OK)).fire());
        await("the module's changes to leave the list", () -> controller.changeCountProperty().get() == 1);

        assertEquals(List.of("Local", "  notes/dupilumab.adoc"), onFx(this::headings));
        assertTrue(EntityHandle.get(one).expectEntity().versions().isEmpty(), "discarded");
        assertTrue(EntityHandle.get(another).expectEntity().versions().isEmpty(), "discarded");
        assertTrue(onlyVersion(kept).uncommitted(), "the other document's change is still waiting");
    }

    @Test
    @DisplayName("A folded section stays folded when the list is rebuilt, and the others stay as they were")
    void aFoldedSectionStaysFolded() throws Exception {
        await("the tray's path", () -> path().getValue() != null);
        Transaction transaction = transaction("changes of two reaches");
        newConcept(transaction, ONE_MODULE, KernelConcept.DEVELOPMENT_PATH);
        newConcept(transaction, keptHereDocument, KernelConcept.DEVELOPMENT_PATH);
        await("the two changes to be listed", () -> controller.changeCountProperty().get() == 2);

        FxToolkit.setupFixture(() -> section(Reach.LOCAL).setExpanded(false));
        newConcept(transaction, keptHereDocument, KernelConcept.DEVELOPMENT_PATH);
        await("the third change to be listed", () -> controller.changeCountProperty().get() == 3);

        assertFalse(onFx(() -> section(Reach.LOCAL).isExpanded()), "folded by the person, and still folded");
        assertTrue(onFx(() -> section(Reach.UBIQUITOUS).isExpanded()));
        assertEquals(2, onFx(() -> section(Reach.LOCAL).getValue().changes().size()), "the folded section has the new change");
    }

    @Test
    @DisplayName("A row's identicon is muted at rest, and in full colour while the row is hovered or selected")
    void identiconsComeToLifeOnTheHoveredAndTheSelectedRow() throws Exception {
        await("the tray's path", () -> path().getValue() != null);
        Transaction transaction = transaction("two components");
        long one = newConcept(transaction, ONE_MODULE, KernelConcept.DEVELOPMENT_PATH);
        long another = newConcept(transaction, ONE_MODULE, KernelConcept.DEVELOPMENT_PATH);
        await("both changes to be listed", () -> controller.changeCountProperty().get() == 2);
        FxRobot robot = new FxRobot();

        robot.moveTo(path());
        assertEquals(List.of(true, true), List.of(isMuted(one), isMuted(another)), "at rest");

        robot.moveTo(badge(one));
        assertEquals(List.of(false, true), List.of(isMuted(one), isMuted(another)), "one is hovered");

        robot.clickOn(badge(one)).moveTo(badge(another));
        assertEquals(List.of(false, false), List.of(isMuted(one), isMuted(another)), "one is selected, the other hovered");

        robot.moveTo(path());
        assertEquals(List.of(false, true), List.of(isMuted(one), isMuted(another)), "one is selected");
    }

    /** The badge on a component's heading. */
    private KonceptBadge badge(long nid) throws Exception {
        return onFx(() -> {
            tray.applyCss();
            tray.layout();
            return tray.lookupAll(".tree-cell").stream().map(node -> (TreeCell<?>) node)
                    .filter(cell -> cell.getItem() instanceof UnpublishedGroup group && group.nid() == nid)
                    .map(cell -> (KonceptBadge) cell.lookup(".koncept-chip")).findFirst().orElseThrow();
        });
    }

    /** Whether the identicon drawn on a component's heading is faded and desaturated. */
    private boolean isMuted(long nid) throws Exception {
        Node identicon = badge(nid).lookup(".koncept-identicon");
        return onFx(() -> identicon.getOpacity() < 1 && identicon.getEffect() != null);
    }

    /** The plugin's part: it says what the service does not have, and what came of sending it. */
    private static final class Service implements AutoCloseable {

        boolean away;
        boolean refuses;
        final List<Set<Long>> requests = new CopyOnWriteArrayList<>();
        private final Set<Long> stamps = new LinkedHashSet<>();
        private final Set<Long> components = new LinkedHashSet<>();
        private UnsentChanges.Rest rest = UnsentChanges.Rest.NONE;

        private final Consumer<CommitBroadcaster.CommitNotification> onCommit = commit -> {
            if (away) {
                for (long nid : commit.stampNids()) {
                    stamps.add(nid);
                }
                for (long nid : commit.componentNids()) {
                    components.add(nid);
                }
            } else if (refuses) {
                rest = UnsentChanges.Rest.ONLY_IN_KOMET;
            }
            answer();
        };
        private final Subscriber<AlertObject> onRequest = request -> {
            if (request.getAlertDescription().isEmpty()) {
                return;
            }
            Set<Long> asked = Set.of(request.getAlertDescription().split(",")).stream().map(Long::valueOf)
                    .collect(Collectors.toSet());
            requests.add(asked);
            if (!away) {
                stamps.removeAll(asked);
                rest = refuses ? UnsentChanges.Rest.ONLY_IN_KOMET : rest;
            }
            answer();
        };

        Service() {
            CommitBroadcaster.subscribe(onCommit);
            AlertStreams.get(UnsentChanges.REQUESTS).addSubscriberWithWeakReference(onRequest);
        }

        private void answer() {
            tell(rest);
            AlertStreams.get(CommitCheck.STREAM).dispatch(new AlertObject("outcome", "",
                    away || refuses ? AlertType.WARNING : AlertType.SUCCESS, AlertCategory.COMMIT));
        }

        void tell(UnsentChanges.Rest rest) {
            AlertStreams.get(UnsentChanges.STREAM).dispatch(new AlertObject("unsent",
                    joined(stamps) + ";" + joined(components) + ";" + rest, AlertType.INFORMATION, AlertCategory.COMMIT));
        }

        private static String joined(Set<Long> nids) {
            return nids.stream().map(String::valueOf).collect(Collectors.joining(","));
        }

        @Override
        public void close() {
            CommitBroadcaster.unsubscribe(onCommit);
            AlertStreams.get(UnsentChanges.REQUESTS).removeSubscriber(onRequest);
            stamps.clear();
            components.clear();
            tell(UnsentChanges.Rest.NONE);
        }
    }

    private static StampedWriter windowSave(String name) {
        return StampedWriter.open(name, State.ACTIVE, KernelConcept.USER, ONE_MODULE, KernelConcept.DEVELOPMENT_PATH);
    }

    private static PublicId publishedConcept(String name) {
        PublicId concept = PublicIds.of(UUID.randomUUID());
        try (StampedWriter writer = windowSave("New concept")) {
            writer.concept(concept);
            writer.fullyQualifiedName(concept, name);
            writer.commit();
        }
        return concept;
    }

    /** What an empty list says, or null while it lists something. */
    private String emptyText() throws Exception {
        return onFx(() -> tray.lookup(".empty-state").isVisible() ? ((Label) tray.lookup(".empty-title")).getText() : null);
    }

    private void awaitCount(int changes) throws Exception {
        await(changes + " listed", () -> controller.changeCountProperty().get() == changes);
    }

    /** The one component heading's lines and tags, as drawn, with everything under it unfolded. */
    private Set<String> drawn(String styleClass) throws Exception {
        return onFx(() -> {
            modules().forEach(module -> module.getChildren().forEach(group -> group.setExpanded(true)));
            tray.applyCss();
            tray.layout();
            return tray.lookupAll(styleClass).stream().map(Label.class::cast)
                    .filter(label -> label.isVisible() && label.getScene() != null && label.getText() != null)
                    .map(Label::getText).collect(Collectors.toSet());
        });
    }

    private void fire(String button) throws Exception {
        FxToolkit.setupFixture(() -> ((Button) tray.lookup(button)).fire());
        WaitForAsyncUtils.waitForFxEvents();
    }

    @Test
    @DisplayName("A name added while the IKE Service is away stays listed, also after a second failure, until it is sent")
    void anAddedNameThatDidNotReachTheServiceStaysListed() throws Exception {
        await("the tray's path", () -> path().getValue() != null);
        PublicId concept = publishedConcept("Lung");
        try (Service service = new Service()) {
            service.away = true;
            try (StampedWriter writer = windowSave("Added name")) {
                writer.semantic(PublicIds.of(UUID.randomUUID()), KernelPattern.DESCRIPTION_PATTERN.publicId(), concept,
                        KernelConcept.ENGLISH_LANGUAGE, "Lung, another name",
                        KernelConcept.DESCRIPTION_NOT_CASE_SENSITIVE, KernelConcept.REGULAR_NAME_DESCRIPTION_TYPE);
                writer.commit();
            }
            awaitCount(1);
            assertNull(emptyText(), "it does not say that everything is published");
            assertTrue(drawn(".change-subtitle").contains("Not on the IKE Service yet"));
            assertTrue(drawn(".kind-tag").contains("Not sent"));
            assertTrue(onFx(() -> tray.lookup(".discard-all-button").isDisabled()), "it is committed");
            // The review window compares it with what was there before, as it does an uncommitted change.
            Callable<UnpublishedChange> listed = () -> ((UnpublishedGroup) modules().getFirst().getChildren().getFirst()
                    .getValue()).changes().getFirst();
            await("the name to be listed as new", () -> listed.call().kind() == UnpublishedChange.Kind.NEW);
            UnpublishedChange name = onFx(listed);
            assertNull(onFx(() -> ChangeDiff.of(name, view().calculator()).before()));
            assertFalse(onFx(() -> tray.lookup(".publish-all-button").isDisabled()));

            fire(".publish-all-button");
            await("the first try", () -> service.requests.size() == 1 && !tray.lookup(".publish-all-button").isDisabled());
            assertEquals(1, onFx(() -> controller.changeCountProperty().get()), "failed again");
            assertNull(emptyText());

            service.away = false;
            fire(".publish-all-button");
            awaitCount(0);
            assertEquals("Everything is published", emptyText());
            assertEquals(2, service.requests.size());
            assertEquals(service.requests.get(0), service.requests.get(1), "the same versions");
        }
    }

    @Test
    @DisplayName("Publish all that fails keeps an edit listed, and the next one sends it")
    void anEditPublishedFromTheTrayWhileTheServiceIsAwayStaysListed() throws Exception {
        await("the tray's path", () -> path().getValue() != null);
        PublicId concept = publishedConcept("Heart");
        try (Service service = new Service()) {
            service.away = true;
            StampedWriter edit = windowSave("Edit");    // not closed: the tray commits its transaction
            edit.fullyQualifiedName(concept, "Heart, renamed");
            awaitCount(2);  // the name and its dialect
            assertFalse(drawn(".change-subtitle").contains("Not on the IKE Service yet"), "not published at all yet");

            fire(".publish-all-button");
            await("it to be said not to be sent", () -> !UnsentChanges.componentNids().isEmpty()
                    && !tray.lookup(".publish-all-button").isDisabled());
            assertEquals(2, onFx(() -> controller.changeCountProperty().get()));
            assertNull(emptyText());
            assertTrue(drawn(".change-subtitle").contains("Not on the IKE Service yet"));
            assertEquals(Set.of("Edited", "Not sent"), drawn(".kind-tag"), "the concept is edited, its name is not sent");
            UnpublishedChange name = onFx(() -> ((UnpublishedGroup) modules().getFirst().getChildren().getFirst().getValue())
                    .changes().getFirst());
            assertEquals(UnpublishedChange.Kind.EDITED, name.kind(), "the service has its earlier version");
            assertNotNull(onFx(() -> ChangeDiff.of(name, view().calculator()).before()));
            assertEquals(List.of(), service.requests, "what just failed is not tried twice");

            service.away = false;
            fire(".publish-all-button");
            awaitCount(0);
            assertEquals("Everything is published", emptyText());
        }
    }

    @Test
    @DisplayName("Of two changes not sent, one row's Publish sends its own")
    void oneOfTwoChangesNotSentIsSentAlone() throws Exception {
        await("the tray's path", () -> path().getValue() != null);
        try (Service service = new Service()) {
            service.away = true;
            long one = PrimitiveData.nid(publishedConcept("One"));
            long another = PrimitiveData.nid(publishedConcept("Another"));
            awaitCount(6);  // each with its name and the name's dialect

            service.away = false;
            fireMenuItem(row -> row instanceof UnpublishedGroup group && group.nid() == one, "Publish this component");
            awaitCount(3);
            assertEquals(another, onlyComponent(onFx(() -> modules().getFirst())));
            assertNull(emptyText());
        }
    }

    @Test
    @DisplayName("Discard all asks for what is not committed, says what is kept, and keeps it")
    void discardAllKeepsWhatIsNotSent() throws Exception {
        await("the tray's path", () -> path().getValue() != null);
        PublicId concept = publishedConcept("Liver");
        try (Service service = new Service()) {
            service.away = true;
            try (StampedWriter writer = windowSave("Added name")) {
                writer.fullyQualifiedName(concept, "Liver, another name");
                writer.commit();
            }
            newConcept(transaction("a change to discard"), ONE_MODULE, KernelConcept.DEVELOPMENT_PATH);
            awaitCount(3);  // that, the name and its dialect

            Platform.runLater(() -> ((Button) tray.lookup(".discard-all-button")).fire());
            await("the question", () -> question() != null);
            assertEquals("Discard 1 unpublished change? The edits are lost and cannot be recovered."
                    + "\n\n2 changes not sent to the IKE Service will be kept.", onFx(() -> question().getContentText()));
            FxToolkit.setupFixture(() -> ((Button) question().lookupButton(ButtonType.OK)).fire());
            awaitCount(2);
            assertTrue(drawn(".kind-tag").contains("Not sent"));
            assertNull(emptyText());
        }
    }

    @Test
    @DisplayName("After a refusal the empty list says that some changes are in Komet only")
    void aRefusedChangeIsNotSaidToBePublished() throws Exception {
        await("the tray's path", () -> path().getValue() != null);
        try (Service service = new Service()) {
            service.refuses = true;
            newConcept(transaction("a change the service refuses"), ONE_MODULE, KernelConcept.DEVELOPMENT_PATH);
            awaitCount(1);
            fire(".publish-all-button");
            awaitCount(0);
            await("the empty text", () -> "Nothing to publish".equals(((Label) tray.lookup(".empty-title")).getText()));
            assertEquals("Some changes are in Komet only, not on the IKE Service.",
                    onFx(() -> ((Label) tray.lookup(".empty-text")).getText()));

            service.tell(UnsentChanges.Rest.SENDING);
            await("a commit on its way", () -> "Publishing…".equals(((Label) tray.lookup(".empty-title")).getText()));
        }
        await("the usual text", () -> "Everything is published".equals(((Label) tray.lookup(".empty-title")).getText()));
    }

    @Test
    @DisplayName("On a local knowledge base what is published leaves the list, and everything is published")
    void onALocalKnowledgeBaseNothingWaits() throws Exception {
        await("the tray's path", () -> path().getValue() != null);
        newConcept(transaction("a change"), ONE_MODULE, KernelConcept.DEVELOPMENT_PATH);
        awaitCount(1);
        assertFalse(onFx(() -> tray.lookup(".discard-all-button").isDisabled()));
        fire(".publish-all-button");
        awaitCount(0);
        assertEquals("Everything is published", emptyText());
    }
}
