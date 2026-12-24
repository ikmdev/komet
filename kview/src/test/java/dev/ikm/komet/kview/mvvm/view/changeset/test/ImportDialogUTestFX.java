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
package dev.ikm.komet.kview.mvvm.view.changeset.test;

import dev.ikm.komet.framework.view.ObservableViewNoOverride;
import dev.ikm.komet.kview.mvvm.view.changeset.ImportController;
import dev.ikm.komet.kview.storage.StorageGestures;
import dev.ikm.tinkar.common.alert.AlertLog;
import dev.ikm.tinkar.common.alert.AlertType;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.coordinate.Coordinates;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.terms.KernelConcept;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.MouseButton;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.carlfx.cognitive.loader.Config;
import org.carlfx.cognitive.loader.FXMLMvvmLoader;
import org.carlfx.cognitive.loader.JFXNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.api.FxToolkit;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;

import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.VIEW_PROPERTIES;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Import Dataset dialog itself, made as the File menu makes it, with a file dropped on it as a
 * person drops one: a file of a kind that a plugin reads is taken, and Import gives it to that
 * plugin, to write as the person signed in; a file of no kind the dialog reads is not taken. The
 * kind is {@link DroppedTrialKind}, made for these tests.
 */
@ExtendWith(ApplicationExtension.class)
class ImportDialogUTestFX {

    private static final File STARTER_DATA = new File("target/data/ike-starter-set-reasoned-pb.zip");
    private static final int WAIT_SECONDS = 30;

    private Stage dialog;
    private Label folder;
    private File dragged;

    @BeforeAll
    static void loadStarterSet() throws Exception {
        assertTrue(STARTER_DATA.exists(), "Starter data must be at " + STARTER_DATA.getAbsolutePath());
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT, Files.createTempDirectory("import-dialog-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        assertTrue(new LoadEntitiesFromProtobufFile(STARTER_DATA).compute().getTotalCount() > 0);
        AlertLog.root();                                             // Warnings and Errors keeps what is reported from here on
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    @BeforeEach
    void showTheDialog() throws Exception {
        DroppedTrialKind.RAN.clear();
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            // The window the dialog is opened from, in which its report is shown.
            stage.setScene(new Scene(new StackPane(new Label("The window the person imports from")), 360, 120));
            stage.setX(40);
            stage.setY(40);
            stage.show();

            // The dialog, as AppMenu.openImport makes it: its view has the person signed in as its author.
            ObservableViewNoOverride view = new ObservableViewNoOverride(Coordinates.View.DefaultView(), "import dialog view");
            view.editCoordinate().authorForChangesProperty().setValue(KernelConcept.KOMET_USER);
            Config config = new Config(ImportController.class.getResource("import.fxml"))
                    .updateViewModel("importViewModel", model ->
                            model.setPropertyValue(VIEW_PROPERTIES, view.makeOverridableViewProperties("ImportDialogUTestFX")));
            JFXNode<Pane, ImportController> made = FXMLMvvmLoader.make(config);

            // A strip above the dialog's pane stands for a file in a folder window: a drag that starts on it
            // carries the file, as a drag out of the Finder does. It is in the dialog's own window because the
            // screen the tests run on keeps a drag in the window it started in.
            folder = new Label("A file in a folder window");
            folder.setMinHeight(40);
            folder.setOnDragDetected(event -> {
                Dragboard dragboard = folder.startDragAndDrop(TransferMode.COPY);
                ClipboardContent content = new ClipboardContent();
                content.putFiles(List.of(dragged));
                dragboard.setContent(content);
                event.consume();
            });
            dialog = new Stage(StageStyle.TRANSPARENT);
            dialog.initOwner(stage);
            dialog.setScene(new Scene(new VBox(folder, made.node()), Color.TRANSPARENT));
            dialog.setX(40);
            dialog.setY(240);
            dialog.show();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @AfterEach
    void closeWindows() throws Exception {
        new FxRobot().release(new MouseButton[0]);
        FxToolkit.setupFixture(() -> dialog.hide());
        FxToolkit.cleanupStages();
    }

    @Test
    void aDroppedFileOfAKindAPluginReadsIsImportedByThatPluginAsThePersonSignedIn() throws Exception {
        dragged = Files.createTempFile("library", DroppedTrialKind.ENDING).toFile();
        dragged.deleteOnExit();
        assertTrue(onFx(() -> button("#importButton").isDisabled()), "nothing to import before a file is chosen");

        new FxRobot().drag(folder, MouseButton.PRIMARY).dropTo("#dropDatasetArea");
        await("the dialog to name the dropped file", () -> dragged.getName().equals(label("#datasetLabel").getText()));
        assertFalse(onFx(() -> button("#importButton").isDisabled()), "Import can be pressed");

        FxToolkit.setupFixture(() -> button("#importButton").fire());
        await("the import to run", () -> DroppedTrialKind.RAN.size() == 1);
        DroppedTrialKind.Ran ran = DroppedTrialKind.RAN.getFirst();
        assertEquals(dragged.toPath(), ran.file());
        assertEquals(KernelConcept.KOMET_USER.nid(), ran.author(), "what it writes is written by the person signed in");
        assertFalse(onFx(() -> dialog.isShowing()), "the dialog closes");
        await("the report", () -> !AlertLog.root().entries().isEmpty()
                && ("Imported " + dragged.getName() + " in the trial.").equals(AlertLog.root().entries().getLast().description()));
        AlertLog.Entry last = AlertLog.root().entries().getLast();
        assertEquals(StorageGestures.IMPORT, last.title());
        assertEquals(AlertType.SUCCESS, last.type());
    }

    @Test
    void aFileOfNoKindTheDialogReadsIsNotTaken() throws Exception {
        dragged = Files.createTempFile("notes", ".txt").toFile();
        dragged.deleteOnExit();
        String before = onFx(() -> label("#datasetLabel").getText());

        new FxRobot().drag(folder, MouseButton.PRIMARY).dropTo("#dropDatasetArea");
        WaitForAsyncUtils.waitForFxEvents();
        WaitForAsyncUtils.sleep(500, TimeUnit.MILLISECONDS);
        WaitForAsyncUtils.waitForFxEvents();

        assertEquals(before, onFx(() -> label("#datasetLabel").getText()), "the dialog names no file");
        assertTrue(onFx(() -> button("#importButton").isDisabled()), "and there is nothing to import");
        assertTrue(DroppedTrialKind.RAN.isEmpty());
    }

    // ── helpers ────────────────────────────────────────────────────────

    private Button button(String id) {
        return (Button) dialog.getScene().lookup(id);
    }

    private Label label(String id) {
        return (Label) dialog.getScene().lookup(id);
    }

    private static <T> T onFx(Callable<T> read) throws Exception {
        return FxToolkit.setupFixture(read);
    }

    private static void await(String what, Callable<Boolean> reached) throws Exception {
        try {
            WaitForAsyncUtils.waitFor(WAIT_SECONDS, TimeUnit.SECONDS, () -> onFx(reached));
        } catch (java.util.concurrent.TimeoutException e) {
            throw new AssertionError("Waited " + WAIT_SECONDS + " s for " + what, e);
        }
    }
}
