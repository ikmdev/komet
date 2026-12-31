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

import dev.ikm.komet.framework.settings.TextSize;
import dev.ikm.komet.framework.settings.TextSizeStylesheet;
import dev.ikm.komet.kview.controls.CountBadge;
import dev.ikm.komet.kview.mvvm.view.journal.SidebarMoreButton;
import dev.ikm.komet.layout.KlSidebarIcons;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.SVGPath;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The icons of the journal's sidebar ({@link KlSidebarIcons}), as kview.css draws them: each at the
 * size it is drawn at inside the icon's 20px box, in the sidebar's grey, and in the window blue
 * while its tray is open. The open tray's button also has a line beside it on the bar's left edge.
 */
@ExtendWith(ApplicationExtension.class)
class JournalSidebarIconsUTestFX {

    private static final Color PLAIN = Color.web("#44495E");     // -Grey-10
    private static final Color TRAY_OPEN = Color.web("#395C9A"); // -Secondary-06
    private static final Color LINE = Color.web("#5896F6");      // -Secondary-04
    private static final Color PLATE = Color.web("#DEEBFF");     // -Secondary-01
    private static final Color PLATE_UNDER_POINTER = Color.web("#CADFFF"); // -Secondary-02

    /** A toggle for every icon of the catalogue but the dots, which the More button draws itself. */
    private final Map<String, ToggleButton> toggles = new LinkedHashMap<>();
    private SidebarMoreButton more;
    /** An entry that has no tray, as a plugin gives one: a button, here with a count. */
    private Button entry;
    private Region workspace;
    private BorderPane root;

    @BeforeEach
    void showSidebar() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            ToggleGroup group = new ToggleGroup();
            VBox sidebar = new VBox();
            sidebar.getStyleClass().addAll("side-bar", "journal-side-bar");
            Map<String, String> shapes = new LinkedHashMap<>();
            shapes.put("magnifier", KlSidebarIcons.MAGNIFIER);
            shapes.put("tree", KlSidebarIcons.TREE);
            shapes.put("light bulb", KlSidebarIcons.LIGHT_BULB);
            shapes.put("pencil", KlSidebarIcons.PENCIL);
            shapes.put("warning", KlSidebarIcons.WARNING);
            shapes.put("document", KlSidebarIcons.DOCUMENT);
            shapes.put("windows", KlSidebarIcons.WINDOWS);
            shapes.put("bin", KlSidebarIcons.BIN);
            shapes.forEach((name, shape) -> {
                SVGPath path = new SVGPath();
                path.setContent(shape);
                Region icon = new Region();
                icon.getStyleClass().add("icon");
                icon.setShape(path);
                ToggleButton toggle = new ToggleButton("ToggleButton");
                // As journal.fxml has them: the icon alone, or beside a count on its corner.
                toggle.setGraphic(switch (name) {
                    case "pencil" -> withCount(icon, 51, "unpublished-changes-graphic");
                    case "windows" -> withCount(icon, 1, "windows-graphic");
                    default -> icon;
                });
                toggle.setToggleGroup(group);
                toggles.put(name, toggle);
                sidebar.getChildren().add(toggle);
            });
            SVGPath envelope = new SVGPath();
            envelope.setContent(KlSidebarIcons.ENVELOPE);
            Region envelopeIcon = new Region();
            envelopeIcon.getStyleClass().add("icon");
            envelopeIcon.setShape(envelope);
            entry = new Button("Button");
            entry.setGraphic(withCount(envelopeIcon, 7, "tray-graphic"));
            sidebar.getChildren().add(entry);
            more = new SidebarMoreButton();
            more.setToggleGroup(group);
            sidebar.getChildren().add(more);

            workspace = new Region();
            workspace.setStyle("-fx-background-color: #E6EBF3;");
            root = new BorderPane(workspace);
            root.setLeft(sidebar);
            Scene scene = new Scene(root, 240, 484);
            scene.getStylesheets().add(SidebarMoreButton.class
                    .getResource("/dev/ikm/komet/kview/mvvm/view/kview.css").toExternalForm());
            // The text size the application gives every window. kview.css sizes the bar in em of
            // it, and without it the scene takes the platform's default font, which is 13px on
            // macOS and not the 12px of the Default text size: the toggle's text is then 15.2px,
            // the count is 16px high and not 14px, and its foot is 1px lower on the icon.
            scene.getStylesheets().add(TextSizeStylesheet.stylesheetUrlFor(TextSize.DEFAULT));
            stage.setScene(scene);
            stage.show();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @AfterEach
    void cleanup() throws Exception {
        FxToolkit.cleanupStages();
    }

    @Test
    void anIconIsGreyAndTurnsBlueWhileItsTrayIsOpen(FxRobot robot) {
        ToggleButton tree = toggles.get("tree");
        robot.moveTo(workspace);
        WaitForAsyncUtils.waitForFxEvents();
        toggles.forEach((name, toggle) -> assertEquals(PLAIN, paintOf(toggle), "the " + name));
        assertEquals(PLAIN, paintOf(more), "the dots of More");

        robot.clickOn(tree);
        robot.moveTo(workspace);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(TRAY_OPEN, paintOf(tree), "with its tray open");
        assertEquals(PLAIN, paintOf(toggles.get("magnifier")), "the others stay as they were");
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "journal-sidebar-icons.png"));
    }

    @Test
    void theOpenTraysButtonHasALineOnTheBarsLeftEdge(FxRobot robot) {
        ToggleButton tree = toggles.get("tree");
        robot.moveTo(workspace);
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(paintsOf(tree).contains(LINE), "no line while its tray is closed");

        robot.clickOn(tree);
        robot.moveTo(workspace);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(List.of(LINE, PLATE), paintsOf(tree), "the line, then the plate");
        Insets line = tree.getBackground().getFills().getFirst().getInsets();
        assertEquals(0, tree.getLayoutX() + line.getLeft(), "the line starts at the bar's left edge");
        assertEquals(3, tree.getWidth() - line.getLeft() - line.getRight(), "the line's width");
        assertEquals(28, tree.getHeight() - line.getTop() - line.getBottom(), "the line's height");
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "journal-sidebar-selected.png"));

        robot.moveTo(tree);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(List.of(LINE, PLATE_UNDER_POINTER), paintsOf(tree), "the line stays under the pointer");
    }

    @Test
    void aCountSitsOnItsIconsTopRightCornerHoweverManyDigitsItHas() {
        for (String name : List.of("pencil", "windows")) {
            ToggleButton toggle = toggles.get(name);
            Region icon = iconOf(toggle);
            Bounds box = icon.localToScene(icon.getLayoutBounds());
            Node badge = toggle.getGraphic().lookup(".change-count-badge");
            Bounds count = badge.localToScene(badge.getBoundsInLocal());
            assertEquals(box.getMaxX(), count.getCenterX(), 0.75,
                    "the middle of the count on the " + name + " is on the right edge of the icon's box");
            assertEquals(box.getMinY() + 2, count.getMaxY(), 0.75,
                    "the foot of the count on the " + name + " just meets the icon");
            assertTrue(count.getMaxX() <= toggle.localToScene(toggle.getLayoutBounds()).getMaxX() + 1,
                    "the count on the " + name + " stays on its button");
        }
    }

    @Test
    void anEntryWithNoTrayIsAButtonDrawnAsTheTogglesAre(FxRobot robot) {
        ToggleButton tree = toggles.get("tree");
        robot.moveTo(workspace);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(tree.getWidth(), entry.getWidth(), "its plate is as wide as a toggle's");
        assertEquals(tree.getHeight(), entry.getHeight(), "and as high");
        assertEquals(tree.getLayoutX(), entry.getLayoutX(), "it stands in the toggles' column");
        assertEquals(PLAIN, paintOf(entry), "its icon is grey");
        Region icon = iconOf(entry);
        Bounds box = icon.localToScene(icon.getLayoutBounds());
        Node badge = entry.getGraphic().lookup(".change-count-badge");
        Bounds count = badge.localToScene(badge.getBoundsInLocal());
        assertEquals(box.getMaxX(), count.getCenterX(), 0.75, "the middle of its count is on the right edge of the icon's box");
        assertEquals(box.getMinY() + 2, count.getMaxY(), 0.75, "the foot of its count just meets the icon");

        // A press opens no tray, so the button is never the open tray's: no line, and its icon stays grey.
        robot.clickOn(entry);
        robot.moveTo(workspace);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(PLAIN, paintOf(entry), "after a press");
        assertFalse(paintsOf(entry).contains(LINE), "no line after a press");
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "journal-sidebar-entry.png"));
    }

    @Test
    void everyIconIsDrawnAtItsOwnSizeInsideItsBox() {
        Map<String, ButtonBase> all = new LinkedHashMap<>(toggles);
        all.put("envelope", entry);
        all.put("dots", more);
        all.forEach((name, toggle) -> {
            Region icon = iconOf(toggle);
            Bounds drawn = icon.getShape().getLayoutBounds();
            assertTrue(drawn.getMinX() >= 0 && drawn.getMinY() >= 0 && drawn.getMaxX() <= 20 && drawn.getMaxY() <= 20,
                    "the " + name + " is drawn on the 20 by 20 grid: " + drawn);
            assertEquals(20, icon.getWidth(), "the " + name + ": its box's width");
            assertEquals(20, icon.getHeight(), "the " + name + ": its box's height");
            assertFalse(icon.isScaleShape(), "the " + name + " is not stretched to its box");
        });
    }

    private static StackPane withCount(Region icon, int count, String graphicStyleClass) {
        CountBadge badge = new CountBadge();
        badge.setCount(count);
        StackPane graphic = new StackPane(icon, badge);
        graphic.getStyleClass().add(graphicStyleClass);
        return graphic;
    }

    private static Region iconOf(ButtonBase toggle) {
        return (Region) toggle.getGraphic().lookup(".icon");
    }

    /** The paints of a toggle's own backgrounds, first to last. */
    private static List<Paint> paintsOf(ButtonBase toggle) {
        return toggle.getBackground().getFills().stream().map(BackgroundFill::getFill).toList();
    }

    private static Paint paintOf(ButtonBase toggle) {
        return iconOf(toggle).getBackground().getFills().getFirst().getFill();
    }
}
