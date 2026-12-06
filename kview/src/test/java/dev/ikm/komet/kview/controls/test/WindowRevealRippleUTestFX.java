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

import dev.ikm.komet.layout_engine.window.WindowSupport;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.api.FxService;
import org.testfx.api.FxToolkit;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The ripple a journal window plays when a gesture goes to it
 * ({@link WindowSupport#playRevealRipple()}): a glow that spreads from the window's own outline,
 * title tab included, and is gone when it ends.
 */
@ExtendWith(ApplicationExtension.class)
class WindowRevealRippleUTestFX {

    private static final double WINDOW_X = 120;
    private static final double WINDOW_Y = 90;
    private static final double WINDOW_WIDTH = 300;
    private static final double WINDOW_HEIGHT = 200;
    private static final double TAB_WIDTH = 80;
    private static final double TAB_HEIGHT = 22;

    /** A window shaped like the journal's: a title tab over a body, the pane itself drawing nothing. */
    private Pane window;
    private Pane desktop;
    private WindowSupport support;

    @BeforeEach
    void showWindow() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            Region tab = new Region();
            tab.setStyle("-fx-background-color: #2B4574;");
            tab.resizeRelocate(0, 0, TAB_WIDTH, TAB_HEIGHT);
            tab.setManaged(false);
            Region body = new Region();
            body.setStyle("-fx-background-color: white;");
            body.resizeRelocate(0, TAB_HEIGHT, WINDOW_WIDTH, WINDOW_HEIGHT - TAB_HEIGHT);
            body.setManaged(false);

            window = new Pane(tab, body);
            window.setPrefSize(WINDOW_WIDTH, WINDOW_HEIGHT);
            // The drop shadow a focused window has: the ripple must not spread from it.
            window.setEffect(new DropShadow(BlurType.GAUSSIAN, Color.rgb(0, 0, 0, 0.30), 28, 0, 0, 10));
            window.relocate(WINDOW_X, WINDOW_Y);

            desktop = new Pane(window);
            desktop.setStyle("-fx-background-color: #D0D0D0;");
            stage.setScene(new Scene(desktop, 560, 400));
            stage.show();
            support = WindowSupport.setupWindowSupport(window);
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @AfterEach
    void cleanup() throws Exception {
        FxToolkit.cleanupStages();
    }

    @Test
    void theRippleSpreadsFromTheWindowsOwnShape(FxRobot robot) {
        List<Node> childrenBefore = List.copyOf(window.getChildren());

        robot.interact(support::playRevealRipple);
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(desktop).getImage(),
                Path.of("target", "window-reveal-ripple.png"));

        ImageView ripple = assertInstanceOf(ImageView.class, window.lookup("." + WindowSupport.REVEAL_RIPPLE_STYLE_CLASS));
        assertEquals(childrenBefore, window.getChildren().subList(0, childrenBefore.size()),
                "the window's own children keep their places");
        assertTrue(ripple.getViewOrder() > 0, "the ripple is drawn behind the window");
        assertTrue(ripple.isMouseTransparent());
        DropShadow glow = assertInstanceOf(DropShadow.class, ripple.getEffect());
        assertTrue(glow.getColor().getBlue() > glow.getColor().getRed(), "the glow is the selection border's blue");

        // The picture the glow is cast from is the window's shape: its tab and its body, without the
        // empty corner beside the tab and without the drop shadow under the window.
        assertTrue(isSolid(ripple, 10, 10), "the title tab");
        assertTrue(isSolid(ripple, WINDOW_WIDTH / 2, WINDOW_HEIGHT / 2), "the body");
        assertTrue(isSolid(ripple, WINDOW_WIDTH - 2, TAB_HEIGHT + 2), "the body's top-right corner");
        assertTrue(!isSolid(ripple, TAB_WIDTH + 20, TAB_HEIGHT / 2), "beside the tab is outside the shape");
        assertTrue(!isSolid(ripple, WINDOW_WIDTH / 2, WINDOW_HEIGHT + 12), "the drop shadow is outside the shape");
        assertTrue(!isSolid(ripple, -4, WINDOW_HEIGHT / 2), "left of the window is outside the shape");
        // And it sits exactly under the window.
        assertTrue(isSolid(ripple, 0.5, 0.5) && !isSolid(ripple, -1.5, 0.5) && !isSolid(ripple, 0.5, -1.5),
                "the shape's corner is the window's corner");
    }

    @Test
    void theRippleLeavesNothingBehind(FxRobot robot) {
        List<Node> childrenBefore = List.copyOf(window.getChildren());

        robot.interact(support::playRevealRipple);
        // Going to the window again while it plays starts over: still one ripple.
        robot.interact(support::playRevealRipple);
        assertEquals(1, window.lookupAll("." + WindowSupport.REVEAL_RIPPLE_STYLE_CLASS).size());

        WaitForAsyncUtils.sleep(1600, TimeUnit.MILLISECONDS);
        WaitForAsyncUtils.waitForFxEvents();
        assertNull(window.lookup("." + WindowSupport.REVEAL_RIPPLE_STYLE_CLASS));
        assertEquals(childrenBefore, List.copyOf(window.getChildren()));
    }

    /** Whether the ripple's picture is solid at a point given in the window's coordinates. */
    private boolean isSolid(ImageView ripple, double windowX, double windowY) {
        Image picture = ripple.getImage();
        int x = (int) Math.floor(windowX - ripple.getLayoutX());
        int y = (int) Math.floor(windowY - ripple.getLayoutY());
        if (x < 0 || y < 0 || x >= picture.getWidth() || y >= picture.getHeight()) {
            return false;
        }
        return picture.getPixelReader().getColor(x, y).getOpacity() > 0.99;
    }
}
