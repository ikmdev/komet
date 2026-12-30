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

import dev.ikm.komet.framework.alerts.InPlaceAlerts;
import dev.ikm.komet.kview.controls.CommitWarnings;
import dev.ikm.komet.kview.controls.Toast;
import dev.ikm.tinkar.common.alert.AlertCategory;
import dev.ikm.tinkar.common.alert.AlertObject;
import dev.ikm.tinkar.common.alert.AlertType;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A change that was not saved is told of over the journal, beside what the journal says of the edit. */
@ExtendWith(ApplicationExtension.class)
class CommitWarningsUTestFX {

    private static final AlertObject UNSAVED = new AlertObject("Change not saved",
            "The server isn’t responding. Your change will be lost when you close Komet.\n\n“Edit lung”",
            AlertType.WARNING, AlertCategory.COMMIT);
    private static final String TOLD =
            "Change not saved. The server isn’t responding. Your change will be lost when you close Komet.";

    private Toast journals;
    private Toast warnings;

    @Start
    void start(Stage stage) {
        StackPane journal = new StackPane();
        stage.setScene(new Scene(journal, 1200, 700));
        stage.show();
        journals = new Toast(journal);
        warnings = CommitWarnings.toastOver(journal);
    }

    @AfterEach
    void close() {
        InPlaceAlerts.setPresenter(_ -> false);
        onFx(() -> List.copyOf(Window.getWindows()).forEach(Window::hide));
    }

    private static void onFx(Runnable work) {
        WaitForAsyncUtils.waitForAsyncFx(5_000, work);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static List<String> toasts() {
        return Window.getWindows().stream().filter(Window::isShowing)
                .flatMap(window -> window.getScene().getRoot().lookupAll(".message").stream())
                .map(label -> ((Label) label).getText()).sorted().toList();
    }

    @Test
    void theWarningIsShownInPlaceOfTheDialog_andStaysBesideWhatTheEditSays() {
        InPlaceAlerts.setPresenter(alert -> CommitWarnings.show(alert, warnings));

        onFx(() -> assertTrue(InPlaceAlerts.show(UNSAVED), "no dialog is needed"));
        onFx(() -> journals.show(Toast.Status.SUCCESS, "Changes published"));

        assertEquals(List.of(TOLD, "Changes published"), toasts());
        List<Double> tops = Window.getWindows().stream().filter(javafx.stage.Popup.class::isInstance)
                .map(Window::getY).sorted().toList();
        assertTrue(tops.get(1) - tops.get(0) >= 50, "one covers the other: " + tops);
    }

    @Test
    void anyOtherAlert_andOneWithNoJournalOpen_isLeftToTheDialog() {
        onFx(() -> {
            assertFalse(CommitWarnings.show(AlertObject.makeWarning("Some items stayed in the Trash", "One."), warnings));
            assertFalse(CommitWarnings.show(UNSAVED, null));
            assertFalse(CommitWarnings.show(UNSAVED, new Toast(new StackPane())), "a journal in no window");
        });
        assertEquals(List.of(), toasts());
    }

    @Test
    void aMessageIsNotCutShortByTheTimeOfTheOneBefore() throws Exception {
        onFx(() -> warnings.show(Toast.Status.FAILURE, "first", 300));
        onFx(() -> warnings.show(Toast.Status.FAILURE, "second", 60_000));
        Thread.sleep(1_500);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(List.of("second"), toasts());

        onFx(() -> warnings.show(Toast.Status.FAILURE, "third", 100));
        Thread.sleep(1_500);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(List.of(), toasts(), "it goes when its own time is up");
    }
}
