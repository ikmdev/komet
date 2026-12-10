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

import dev.ikm.komet.framework.view.ObservableViewNoOverride;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.mvvm.view.changes.UnpublishedChangesController;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.coordinate.Coordinates;
import dev.ikm.tinkar.entity.ConceptEntity;
import dev.ikm.tinkar.entity.ConceptRecord;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.EntityVersion;
import dev.ikm.tinkar.entity.StampEntity;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.entity.transaction.Transaction;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.KernelConcept;
import dev.ikm.tinkar.terms.State;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TreeView;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxToolkit;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;

import java.io.File;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
 */
@ExtendWith(ApplicationExtension.class)
class UnpublishedChangesTrayUTestFX {

    private static final File STARTER_DATA = new File("target/data/ike-starter-set-reasoned-pb.zip");

    private static final ConceptFacade ONE_MODULE = KernelConcept.SOLOR_OVERLAY_MODULE;
    private static final ConceptFacade ANOTHER_MODULE = KernelConcept.PRIMORDIAL_MODULE;
    private static final int WAIT_SECONDS = 30;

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
            ViewProperties journalView = new ObservableViewNoOverride(Coordinates.View.DefaultView(), "journal view")
                    .makeOverridableViewProperties("journal");
            controller = new UnpublishedChangesController(journalView, UUID.randomUUID(), window -> { });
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
    }

    private static <T> T onFx(Callable<T> read) throws Exception {
        return FxToolkit.setupFixture(read);
    }

    private void await(String what, Callable<Boolean> reached) throws Exception {
        try {
            WaitForAsyncUtils.waitFor(WAIT_SECONDS, TimeUnit.SECONDS, () -> onFx(reached));
        } catch (java.util.concurrent.TimeoutException e) {
            throw new AssertionError("Waited " + WAIT_SECONDS + " s for " + what + "; the tray lists "
                    + onFx(() -> controller.changeCountProperty().get() + " and says \"" + modules().getText() + "\""), e);
        }
    }

    private Label modules() {
        return (Label) tray.lookup(".publish-to-modules");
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
        assertFalse(onFx(() -> modules().getParent().isVisible()), "with nothing listed no module is named");

        Transaction transaction = new Transaction("two changes in two modules");
        long one = newConcept(transaction, ONE_MODULE, writtenOn);
        long another = newConcept(transaction, ANOTHER_MODULE, writtenOn);

        await("both changes to be listed", () -> controller.changeCountProperty().get() == 2
                && "2 modules".equals(modules().getText()));
        assertTrue(onFx(() -> modules().getParent().isVisible()), "the line that names the modules");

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
    @DisplayName("The row of a change discarded a moment before is drawn, and then leaves the list")
    void theRowOfAChangeJustDiscardedIsDrawn() throws Exception {
        await("the tray's path", () -> path().getValue() != null);
        Transaction transaction = new Transaction("a change to discard");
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
}
