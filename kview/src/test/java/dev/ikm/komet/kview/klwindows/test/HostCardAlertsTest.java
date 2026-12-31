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
package dev.ikm.komet.kview.klwindows.test;

import dev.ikm.komet.framework.view.ObservableViewNoOverride;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.klwindows.CardKlWindow;
import dev.ikm.komet.kview.klwindows.EntityKlWindowState;
import dev.ikm.komet.layout.alert.KlCardAlert;
import dev.ikm.komet.layout.alert.StillFits;
import dev.ikm.komet.preferences.KometPreferences;
import dev.ikm.komet.preferences.KometPreferencesImpl;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.coordinate.Coordinates;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.MenuButton;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A question over a real host card in its journal window: which of the card's own controls it leaves
 * working, and what the journal's close does with it.
 */
class HostCardAlertsTest {

    private static final File STARTER_DATA = new File("target/data", "ike-starter-set-reasoned-pb.zip");

    private final List<String> answers = new ArrayList<>();
    private KometPreferences root;
    private CardKlWindow window;
    private StackPane workspace;
    private Stage stage;

    @BeforeAll
    static void start() throws Exception {
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT, Files.createTempDirectory("host-card-alerts-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        assertTrue(new LoadEntitiesFromProtobufFile(STARTER_DATA).compute().getTotalCount() > 0);
        ClosedCardReleaseTest.selectHeadlessFx();
        CompletableFuture<Void> started = new CompletableFuture<>();
        Platform.startup(() -> started.complete(null));
        started.orTimeout(20, TimeUnit.SECONDS).join();
        Platform.setImplicitExit(false);                            // each test closes the only stage
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    @BeforeEach
    void openCard() {
        root = KometPreferencesImpl.getConfigurationRootPreferences().node("test-host-card-alerts");
        ViewProperties journalView = read(() -> new ObservableViewNoOverride(Coordinates.View.DefaultView(), "journal view")
                .makeOverridableViewProperties("journal"));
        KometPreferences windowNode = root.node("card-window");
        windowNode.put(EntityKlWindowState.WINDOW_ID, UUID.randomUUID().toString());
        windowNode.put(EntityKlWindowState.WINDOW_TYPE, CardKlWindow.CARD_WINDOW_TYPE.toString());
        read(() -> {
            window = CardKlWindow.create(UUID.randomUUID(), new ClosedCardReleaseTest.TestCardProvider(), journalView,
                    windowNode);
            window.card().setOnCloseRequest(window::closeTile);
            workspace = new StackPane(window.fxObject());
            stage = new Stage();
            stage.setScene(new Scene(workspace, 700, 500));
            stage.show();
            window.onShown();                                       // realizes the card on a later turn
            return null;
        });
        read(() -> null);
    }

    @AfterEach
    void closeStage() throws Exception {
        read(() -> {
            stage.close();
            return null;
        });
        root.removeNode();
        root.flush();
    }

    @Test
    void whileACardAsksOnlyItsCloseControlWorks() {
        MenuButton coordinate = read(() -> (MenuButton) workspace.lookup(".menu-button"));
        Node close = read(() -> workspace.lookup(".dynamic-card-close-button"));
        assertFalse(read(coordinate::isDisabled));

        ask();
        assertTrue(read(coordinate::isDisabled));
        assertFalse(read(close::isDisabled));

        read(() -> {
            ((javafx.scene.control.Button) workspace.lookup("#cardAlertChoice1")).fire();
            return null;
        });
        assertEquals(List.of("discarded"), answers);
        assertFalse(read(coordinate::isDisabled));
    }

    @Test
    void closingTheCardIsCancelAndTheCardIsReleased() throws InterruptedException {
        ask();
        closeAndExpectRelease("the question keeps the closed card in memory");
        assertEquals(List.of("kept"), answers);
    }

    @Test
    void aCardThatAskedNothingIsReleasedToo() throws InterruptedException {
        closeAndExpectRelease("something other than a question keeps the closed card in memory");
        assertEquals(List.of(), answers);
    }

    private void closeAndExpectRelease(String message) throws InterruptedException {
        WeakReference<Object> card = new WeakReference<>(window.card());
        read(() -> {
            window.closeTile();
            workspace.getChildren().clear();
            return null;
        });
        window = null;
        for (int i = 0; i < 40 && card.get() != null; i++) {
            System.gc();
            read(() -> {
                workspace.setOpacity(workspace.getOpacity() == 1 ? 0.99 : 1);      // drawn again, without the card
                return null;
            });
            Thread.sleep(50);
        }
        assertNull(card.get(), message);
    }

    private void ask() {
        read(() -> {
            window.card().alerts().show(KlCardAlert.question("Discard 3 edits?", StillFits.ALWAYS)
                    .destructiveChoice("Discard", () -> answers.add("discarded"))
                    .cancel("Keep Edits", () -> answers.add("kept")).build());
            workspace.applyCss();
            workspace.layout();
            return null;
        });
    }

    private static <T> T read(Supplier<T> body) {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(body.get());
            } catch (Throwable t) {
                result.completeExceptionally(t);
            }
        });
        return result.orTimeout(10, TimeUnit.SECONDS).join();
    }
}
