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
import javafx.geometry.VerticalDirection;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ScrollBar;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testfx.api.FxRobot;
import org.testfx.api.FxService;
import org.testfx.api.FxToolkit;
import org.testfx.util.WaitForAsyncUtils;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The workspace's scroll bars stay out of sight until the pointer is used over the workspace. They then
 * show dimmed, show in full under the pointer, and fade out once the pointer rests or leaves.
 */
class KLWorkspaceScrollBarsUTestFX {

    private static final double HIDDEN = 0;
    private static final double DIMMED = 0.5;
    private static final double FULL = 1;

    /** Longer than the pointer's rest before the bars go and their fade together. */
    private static final long PAST_IDLE_MILLIS = 2500;

    private final FxRobot robot = new FxRobot();

    private HBox root;
    private Pane neighbour;
    private KLWorkspace workspace;
    private ScrollBar vertical;
    private ScrollBar horizontal;

    @BeforeAll
    static void startToolkit() throws Exception {
        FxToolkit.registerPrimaryStage();
    }

    @BeforeEach
    void showWorkspaceBesideAPane() throws Exception {
        FxToolkit.setupStage(stage -> {
            neighbour = new Pane();
            neighbour.setMinWidth(200);
            workspace = new KLWorkspace();
            HBox.setHgrow(workspace, Priority.ALWAYS);
            root = new HBox(neighbour, workspace);
            // The thumb takes its colour from the palette, which the app has on its root.
            root.getStylesheets().add(KLWorkspace.class.getResource("/dev/ikm/komet/kview/mvvm/view/kview.css").toExternalForm());
            stage.setScene(new Scene(root, 1200, 800));
            stage.show();
        });
        WaitForAsyncUtils.waitForFxEvents();
        vertical = scrollBar(Orientation.VERTICAL);
        horizontal = scrollBar(Orientation.HORIZONTAL);
        robot.moveTo(neighbour);
        awaitOpacity(vertical, HIDDEN);
    }

    @AfterEach
    void closeStage() throws Exception {
        robot.release(MouseButton.PRIMARY);
        FxToolkit.cleanupStages();
    }

    @Test
    void theBarsShowDimmedWhileThePointerMovesAndGoWhenItRests() throws Exception {
        capture("hidden");

        robot.moveTo(workspace);
        awaitOpacity(vertical, DIMMED);
        awaitOpacity(horizontal, DIMMED);
        capture("dimmed");

        Thread.sleep(PAST_IDLE_MILLIS);
        assertEquals(HIDDEN, vertical.getOpacity(), 0.01);
        assertEquals(HIDDEN, horizontal.getOpacity(), 0.01);

        robot.moveBy(20, 20);
        awaitOpacity(vertical, DIMMED);
    }

    @Test
    void theBarsGoAtOnceWhenThePointerLeaves() throws Exception {
        robot.moveTo(workspace);
        awaitOpacity(vertical, DIMMED);

        robot.moveTo(neighbour);

        // Sooner than the pointer's rest alone would take them away.
        WaitForAsyncUtils.waitFor(1, TimeUnit.SECONDS, () -> vertical.getOpacity() < 0.01);
    }

    @Test
    void scrollingShowsTheBars() throws Exception {
        robot.moveTo(workspace);
        Thread.sleep(PAST_IDLE_MILLIS);
        assertEquals(HIDDEN, vertical.getOpacity(), 0.01);

        robot.scroll(VerticalDirection.DOWN);

        awaitOpacity(vertical, DIMMED);
    }

    @Test
    void theBarUnderThePointerShowsInFullAndStays() throws Exception {
        robot.moveTo(workspace);
        robot.moveTo(vertical.lookup(".thumb"));
        awaitOpacity(vertical, FULL);
        capture("hovered");

        Thread.sleep(PAST_IDLE_MILLIS);

        assertEquals(FULL, vertical.getOpacity(), 0.01);
        assertEquals(HIDDEN, horizontal.getOpacity(), 0.01);
    }

    @Test
    void aBarBeingDraggedStaysInFullWhenThePointerSlipsOffTheWorkspace() throws Exception {
        robot.moveTo(workspace);
        robot.moveTo(vertical.lookup(".thumb"));
        robot.press(MouseButton.PRIMARY);
        robot.moveBy(0, 80);
        assertTrue(workspace.getViewportVvalue() > 0, "dragging the thumb scrolls the workspace");

        robot.moveTo(neighbour);
        Thread.sleep(PAST_IDLE_MILLIS);
        assertEquals(FULL, vertical.getOpacity(), 0.01);

        robot.release(MouseButton.PRIMARY);
        awaitOpacity(vertical, HIDDEN);
    }

    /** The workspace's own bar, not one inside a window on it. */
    private ScrollBar scrollBar(Orientation orientation) {
        Parent scrollPane = (Parent) workspace.lookup(".scroll-pane");
        return scrollPane.getChildrenUnmodifiable().stream()
                .filter(ScrollBar.class::isInstance)
                .map(ScrollBar.class::cast)
                .filter(bar -> bar.getOrientation() == orientation)
                .findFirst()
                .orElseThrow();
    }

    private void awaitOpacity(ScrollBar bar, double opacity) throws Exception {
        WaitForAsyncUtils.waitFor(3, TimeUnit.SECONDS, () -> Math.abs(bar.getOpacity() - opacity) < 0.01);
    }

    private void capture(String state) {
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "workspace-scroll-bars-" + state + ".png"));
    }
}
