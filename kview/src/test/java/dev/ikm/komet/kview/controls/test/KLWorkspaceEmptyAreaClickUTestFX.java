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

import dev.ikm.komet.kview.controls.KLWorkspace;
import javafx.geometry.Orientation;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ScrollBar;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testfx.api.FxRobot;
import org.testfx.api.FxToolkit;
import org.testfx.util.WaitForAsyncUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Only a deliberate click on an empty area of the workspace counts as one, which is what collapses the
 * journal's left tray. A drag that happens to end over an empty area does not.
 */
class KLWorkspaceEmptyAreaClickUTestFX {

    private final FxRobot robot = new FxRobot();

    private KLWorkspace workspace;
    private int clicks;
    private int emptyAreaClicks;

    @BeforeAll
    static void startToolkit() throws Exception {
        FxToolkit.registerPrimaryStage();
    }

    @BeforeEach
    void showWorkspace() throws Exception {
        FxToolkit.setupStage(stage -> {
            workspace = new KLWorkspace();
            workspace.addEventHandler(MouseEvent.MOUSE_CLICKED, mouseEvent -> {
                clicks++;
                if (KLWorkspace.isEmptyAreaClick(mouseEvent)) {
                    emptyAreaClicks++;
                }
            });
            stage.setScene(new Scene(workspace, 1200, 800));
            stage.show();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @AfterEach
    void closeStage() throws Exception {
        robot.release(MouseButton.PRIMARY);
        FxToolkit.cleanupStages();
    }

    @Test
    void aClickOnAnEmptyAreaCounts() {
        robot.moveTo(workspace);
        robot.clickOn(MouseButton.PRIMARY);

        assertEquals(1, emptyAreaClicks);
    }

    @Test
    void aScrollBarDragReleasedOverAnEmptyAreaDoesNotCount() {
        robot.moveTo(verticalScrollBar().lookup(".thumb"));
        robot.press(MouseButton.PRIMARY);
        robot.moveBy(-300, 80);
        robot.release(MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();

        assertTrue(workspace.getViewportVvalue() > 0, "dragging the thumb scrolls the workspace");
        assertEquals(1, clicks, "JavaFX sends a click for the drag");
        assertEquals(0, emptyAreaClicks);
    }

    @Test
    void aDragAcrossAnEmptyAreaDoesNotCount() {
        robot.moveTo(workspace);
        robot.press(MouseButton.PRIMARY);
        robot.moveBy(120, 80);
        robot.release(MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();

        assertEquals(1, clicks, "JavaFX sends a click for the drag");
        assertEquals(0, emptyAreaClicks);
    }

    private ScrollBar verticalScrollBar() {
        Parent scrollPane = (Parent) workspace.lookup(".scroll-pane");
        return scrollPane.getChildrenUnmodifiable().stream()
                .filter(ScrollBar.class::isInstance)
                .map(ScrollBar.class::cast)
                .filter(bar -> bar.getOrientation() == Orientation.VERTICAL)
                .findFirst()
                .orElseThrow();
    }
}
