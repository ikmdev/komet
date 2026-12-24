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
package dev.ikm.komet.kview.storage.test;

import dev.ikm.komet.kview.storage.StorageGestures;
import dev.ikm.komet.layout.storage.KlFileImportProvider;
import dev.ikm.komet.layout.storage.KlFileImportProvider.Outcome;
import dev.ikm.komet.layout.storage.KlFileImportProvider.Question;
import dev.ikm.tinkar.common.alert.AlertLog;
import dev.ikm.tinkar.common.alert.AlertType;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.coordinate.Coordinates;
import dev.ikm.tinkar.coordinate.edit.EditCoordinate;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxToolkit;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Importing a file of a kind that a plugin reads, through the gesture the Import Dataset dialog
 * uses: the one question is asked before the import runs, Cancel imports nothing, a yes runs it,
 * and what it did is kept in Warnings and Errors. The kind is one made for the test, which reads
 * any file and writes nothing.
 */
@ExtendWith(ApplicationExtension.class)
class ImportWithUTestFX {

    private static final File STARTER_DATA = new File("target/data/ike-starter-set-reasoned-pb.zip");
    private static final int WAIT_SECONDS = 30;
    private static final Question QUESTION = new Question("This knowledge base already has 2 of these documents, with other text."
            + " Save the file's text as a new version of each?", "• One\n• Two\n\nThe text each has now stays in its history.\nCancel imports nothing.",
            "Save New Versions");

    private Label from;
    private File file;

    @BeforeAll
    static void loadStarterSet() throws Exception {
        assertTrue(STARTER_DATA.exists(), "Starter data must be at " + STARTER_DATA.getAbsolutePath());
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT, Files.createTempDirectory("import-with-test").toFile());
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
    void showWindow() throws Exception {
        file = Files.createTempFile("library", ".trial").toFile();
        file.deleteOnExit();
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            from = new Label("The window the person imports from");
            stage.setScene(new Scene(new StackPane(from), 480, 320));
            stage.show();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @AfterEach
    void closeWindows() throws Exception {
        FxToolkit.setupFixture(() -> {
            DialogPane left = question();
            if (left != null) {
                ((Button) left.lookupButton(ButtonType.CANCEL)).fire();
            }
        });
        FxToolkit.cleanupStages();
    }

    @Test
    void theQuestionIsAskedBeforeTheImportRunsAndCancelImportsNothing() throws Exception {
        Trial trial = new Trial(Optional.empty(), Optional.of(QUESTION), new Outcome(true, "Imported 2 new versions."));
        int kept = AlertLog.root().entries().size();
        CountDownLatch done = importWith(trial);

        await("the question", () -> question() != null);
        assertEquals("importChangeDialog", onFx(() -> question().getId()));
        assertEquals(QUESTION.header(), onFx(() -> question().getHeaderText()));
        assertEquals(QUESTION.detail(), onFx(() -> question().getContentText()));
        assertEquals(List.of("Save New Versions", "Cancel"), onFx(() -> question().getButtonTypes().stream().map(ButtonType::getText).toList()));
        assertEquals(0, trial.ran.get(), "nothing is imported before the answer");

        FxToolkit.setupFixture(() -> ((Button) question().lookupButton(ButtonType.CANCEL)).fire());
        assertTrue(done.await(WAIT_SECONDS, TimeUnit.SECONDS), "the gesture ends");
        assertEquals(0, trial.ran.get(), "Cancel imports nothing");
        assertEquals(kept, AlertLog.root().entries().size(), "and there is nothing to report");
    }

    @Test
    void aYesRunsTheImportAndWhatItDidIsKept() throws Exception {
        Trial trial = new Trial(Optional.empty(), Optional.of(QUESTION), new Outcome(true, "Imported 2 new versions."));
        CountDownLatch done = importWith(trial);

        await("the question", () -> question() != null);
        FxToolkit.setupFixture(() -> ((Button) question().lookupButton(question().getButtonTypes().stream()
                .filter(type -> type.getText().equals("Save New Versions")).findFirst().orElseThrow())).fire());
        assertTrue(done.await(WAIT_SECONDS, TimeUnit.SECONDS), "the gesture ends");
        assertEquals(1, trial.ran.get());
        AlertLog.Entry last = AlertLog.root().entries().getLast();
        assertEquals(StorageGestures.IMPORT, last.title());
        assertEquals("Imported 2 new versions.", last.description());
        assertEquals(AlertType.SUCCESS, last.type());
    }

    @Test
    void anImportThatChangesNothingHereAsksNothing() throws Exception {
        Trial trial = new Trial(Optional.empty(), Optional.empty(), new Outcome(false, "Imported 1 document. For 1 document nothing was done."));
        CountDownLatch done = importWith(trial);

        assertTrue(done.await(WAIT_SECONDS, TimeUnit.SECONDS), "the gesture ends");
        assertNull(onFx(ImportWithUTestFX::question), "no question");
        assertEquals(1, trial.ran.get());
        AlertLog.Entry last = AlertLog.root().entries().getLast();
        assertEquals("Imported 1 document. For 1 document nothing was done.", last.description());
        assertEquals(AlertType.WARNING, last.type(), "an import that did not do all of it is kept as a warning");
    }

    @Test
    void aFileThatIsRefusedIsReportedAndNothingIsAskedOrImported() throws Exception {
        Trial trial = new Trial(Optional.of(new Outcome(false, "Nothing was imported: the file has no IKE Document in it.")), Optional.of(QUESTION),
                new Outcome(true, "never reached"));
        CountDownLatch done = importWith(trial);

        assertTrue(done.await(WAIT_SECONDS, TimeUnit.SECONDS), "the gesture ends");
        assertNull(onFx(ImportWithUTestFX::question), "no question");
        assertEquals(0, trial.ran.get());
        AlertLog.Entry last = AlertLog.root().entries().getLast();
        assertEquals(StorageGestures.IMPORT, last.title());
        assertEquals("Nothing was imported: the file has no IKE Document in it.", last.description());
        assertEquals(AlertType.WARNING, last.type());
    }

    @Test
    void theToastShowsTheShortLineAndWarningsAndErrorsKeepsTheFullAccount() throws Exception {
        String brief = "Imported 20 documents. 7 complex concepts were written, unpublished.";
        String report = "Imported from examples.zip: 20 documents. They are saved only in this knowledge base, and the Documents tray"
                + " lists them under In this knowledge base. 7 complex concepts were written, unpublished; Unpublished changes lists them.";
        CountDownLatch done = importWith(new Trial(Optional.empty(), Optional.empty(), new Outcome(true, brief, report)));
        assertTrue(done.await(WAIT_SECONDS, TimeUnit.SECONDS), "the gesture ends");
        await("the toast of the import", () -> toasts().contains(brief));
        assertFalse(onFx(ImportWithUTestFX::toasts).contains(report), "a toast is one line as wide as its text, so it has the short line");
        AlertLog.Entry kept = AlertLog.root().entries().getLast();
        assertEquals(report, kept.description(), "the full account is kept");
        assertEquals(AlertType.SUCCESS, kept.type());

        String why = "Nothing was imported from no-id.adoc: it has no document ID. Warnings and Errors has more.";
        String reasons = "Nothing was imported from no-id.adoc. “A file with no identity” (no-id.adoc) has no :document-id: line in its"
                + " header, so Komet cannot tell which document it is.";
        Trial refused = new Trial(Optional.of(new Outcome(false, why, reasons)), Optional.empty(), new Outcome(true, "never reached"));
        CountDownLatch refusal = importWith(refused);
        assertTrue(refusal.await(WAIT_SECONDS, TimeUnit.SECONDS), "the gesture ends");
        await("the toast of the refusal", () -> toasts().contains(why));
        assertFalse(onFx(ImportWithUTestFX::toasts).contains(reasons));
        assertEquals(0, refused.ran.get());
        assertEquals(reasons, AlertLog.root().entries().getLast().description());
        assertEquals(AlertType.WARNING, AlertLog.root().entries().getLast().type());
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    /** Starts the gesture on the JavaFX thread; the latch opens when it is done, refused or given up. */
    private CountDownLatch importWith(Trial trial) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        FxToolkit.setupFixture(() -> StorageGestures.importWith(from, file, trial, Coordinates.Edit.Default(), done::countDown));
        return done;
    }

    /** The question an import asks, while it waits for an answer. */
    private static DialogPane question() {
        return Window.getWindows().stream()
                .filter(window -> window.isShowing() && window.getScene() != null && window.getScene().getRoot() instanceof DialogPane)
                .map(window -> (DialogPane) window.getScene().getRoot())
                .findFirst().orElse(null);
    }

    /** The messages of the toasts that are shown. */
    private static List<String> toasts() {
        return Window.getWindows().stream()
                .filter(window -> window.isShowing() && window.getScene() != null)
                .map(window -> window.getScene().getRoot().lookup(".toast .message"))
                .filter(Label.class::isInstance)
                .map(message -> ((Label) message).getText())
                .toList();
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

    /** A kind of file made for the test: it reads any file, and keeps how often its import ran. */
    private static final class Trial implements KlFileImportProvider {
        private final Optional<Outcome> refusal;
        private final Optional<Question> question;
        private final Outcome outcome;
        final AtomicInteger ran = new AtomicInteger();

        Trial(Optional<Outcome> refusal, Optional<Question> question, Outcome outcome) {
            this.refusal = refusal;
            this.question = question;
            this.outcome = outcome;
        }

        @Override
        public String kindName() {
            return "Trial files";
        }

        @Override
        public List<String> extensions() {
            return List.of(".trial");
        }

        @Override
        public boolean reads(Path file) {
            return true;
        }

        @Override
        public Reading read(Path file) {
            return new Reading() {
                @Override
                public Optional<Outcome> refusal() {
                    return refusal;
                }

                @Override
                public Optional<Question> question() {
                    return question;
                }

                @Override
                public Outcome run(ViewCalculator view, EditCoordinate edit) {
                    ran.incrementAndGet();
                    return outcome;
                }
            };
        }
    }
}
