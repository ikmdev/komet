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
package dev.ikm.komet.kview.controls.test;

import dev.ikm.komet.kview.controls.Toast;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxToolkit;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * One Toast shows one message at a time. A message that is shown while another still is takes its
 * place and has its own whole time: before, the earlier message's timer went on and hid the later
 * message when the earlier one's time was over. A program can also hide the Toast itself, when what
 * it tells of is gone.
 */
@ExtendWith(ApplicationExtension.class)
class ToastUTestFX {

    private Stage stage;
    private Toast toast;

    @BeforeEach
    void showWindow() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            this.stage = stage;
            StackPane root = new StackPane(new Label("A window"));
            stage.setScene(new Scene(root, 400, 300));
            stage.show();
            toast = new Toast(root);
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @AfterEach
    void closeStage() throws Exception {
        FxToolkit.setupFixture(() -> {
            toast.hide();
            stage.close();
        });
    }

    /** The messages of the toasts that are shown. */
    private static List<String> shown() throws Exception {
        return FxToolkit.setupFixture(() -> Window.getWindows().stream()
                .filter(window -> window.isShowing() && window.getScene() != null)
                .map(window -> window.getScene().getRoot().lookup(".toast .message"))
                .filter(Label.class::isInstance)
                .map(message -> ((Label) message).getText())
                .toList());
    }

    private void show(String message, int millis) throws Exception {
        FxToolkit.setupFixture(() -> toast.show(Toast.Status.SUCCESS, message, millis));
    }

    @Test
    void aSecondMessageTakesTheFirstsPlaceAndHasItsOwnWholeTime() throws Exception {
        show("First", 600);
        assertEquals(List.of("First"), shown());
        Thread.sleep(300);
        show("Second", 4000);
        assertEquals(List.of("Second"), shown(), "one toast, with the later message");
        // The first message's time and its fading are over a second after it was shown.
        Thread.sleep(1500);
        assertEquals(List.of("Second"), shown(), "the first message's timer does not hide the second");
    }

    @Test
    void aMessageIsHiddenWhenItsTimeIsOver() throws Exception {
        show("Done", 200);
        assertEquals(List.of("Done"), shown());
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> shown().isEmpty());
    }

    @Test
    void aProgramCanHideItAndShowAnotherMessageAfterwards() throws Exception {
        show("Saved", 10_000);
        assertEquals(List.of("Saved"), shown());
        FxToolkit.setupFixture(toast::hide);
        assertEquals(List.of(), shown());
        FxToolkit.setupFixture(toast::hide);                        // twice is the same as once
        show("Saved again", 10_000);
        assertEquals(List.of("Saved again"), shown());
        // The time of the message that was hidden hides nothing later either.
        FxToolkit.setupFixture(toast::hide);
        assertEquals(List.of(), shown());
    }
}
