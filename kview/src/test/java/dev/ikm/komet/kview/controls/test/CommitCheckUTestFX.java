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

import dev.ikm.komet.kview.controls.CommitCheck;
import dev.ikm.komet.kview.controls.Toast;
import dev.ikm.tinkar.common.alert.AlertCategory;
import dev.ikm.tinkar.common.alert.AlertObject;
import dev.ikm.tinkar.common.alert.AlertStreams;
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

/** An edit is said to be published only if the server saved it, or there is no server. */
@ExtendWith(ApplicationExtension.class)
class CommitCheckUTestFX {

    private static final String PUBLISHED = "Changes published";

    private Toast toast;

    @Start
    void start(Stage stage) {
        StackPane journal = new StackPane();
        stage.setScene(new Scene(journal, 1200, 700));
        stage.show();
        toast = new Toast(journal);
    }

    @AfterEach
    void close() {
        onFx(() -> List.copyOf(Window.getWindows()).forEach(Window::hide));
    }

    private static void onFx(Runnable work) {
        WaitForAsyncUtils.waitForAsyncFx(5_000, work);
        WaitForAsyncUtils.waitForFxEvents();
    }

    /** A commit, as far as this side of it goes: its outcomes come on the committing thread. */
    private static void commit(AlertType... outcomes) {
        for (AlertType outcome : outcomes) {
            AlertStreams.get(CommitCheck.STREAM).dispatch(new AlertObject("", "", outcome, AlertCategory.COMMIT));
        }
    }

    private List<String> saidAfter(AlertType... outcomes) {
        onFx(() -> {
            CommitCheck check = CommitCheck.start();
            commit(outcomes);
            check.show(toast, PUBLISHED);
        });
        return toasts();
    }

    private static List<String> toasts() {
        return Window.getWindows().stream().filter(Window::isShowing)
                .flatMap(window -> window.getScene().getRoot().lookupAll(".message").stream())
                .map(label -> ((Label) label).getText()).toList();
    }

    @Test
    void onALocalKnowledgeBase_noOutcomeComes_andItIsPublished() {
        assertEquals(List.of(PUBLISHED), saidAfter());
    }

    @Test
    void acceptedByTheServer_itIsPublished() {
        assertEquals(List.of(PUBLISHED), saidAfter(AlertType.SUCCESS));
    }

    @Test
    void whenAnyOfItWasNotSaved_nothingIsSaidOfIt() {
        assertEquals(List.of(), saidAfter(AlertType.WARNING));
        assertEquals(List.of(), saidAfter(AlertType.SUCCESS, AlertType.WARNING));
        assertEquals(List.of(), saidAfter(AlertType.INFORMATION, AlertType.WARNING));
    }

    @Test
    void localData_isSaidToBeKeptInKomet() {
        assertEquals(List.of("Changes kept in Komet only, not sent to the IKE Service"), saidAfter(AlertType.INFORMATION));
    }

    @Test
    void partlyLocalData_isSaidToBePartlyKept() {
        assertEquals(List.of("Changes published, but some were kept in Komet only"),
                saidAfter(AlertType.INFORMATION, AlertType.SUCCESS));
    }

    @Test
    void theFailureOfTheCommitBefore_orOfAnotherThread_isNotThisOnes() throws Exception {
        saidAfter(AlertType.WARNING);
        onFx(() -> {
            CommitCheck check = CommitCheck.start();
            Thread other = Thread.ofPlatform().start(() -> commit(AlertType.WARNING));
            try {
                other.join();
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            check.show(toast, PUBLISHED);
        });
        assertEquals(List.of(PUBLISHED), toasts());
    }

    @Test
    void aCommitOnAnotherThread_isFollowedThere() throws Exception {
        CommitCheck check = new CommitCheck();
        Thread.ofPlatform().start(() -> {
            check.follow();
            commit(AlertType.WARNING);
        }).join();
        onFx(() -> check.show(toast, PUBLISHED));
        assertEquals(List.of(), toasts());
    }
}
