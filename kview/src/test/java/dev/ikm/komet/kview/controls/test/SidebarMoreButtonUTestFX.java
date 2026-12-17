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

import dev.ikm.komet.kview.mvvm.view.journal.SidebarMoreButton;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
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
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The More button of the journal's sidebar ({@link SidebarMoreButton}) on a stand-in for the sidebar:
 * pressed, it opens its context menu and stays unselected; a choice runs the panel's action; pressed while
 * selected, it lets go.
 */
@ExtendWith(ApplicationExtension.class)
class SidebarMoreButtonUTestFX {

    /**
     * How far a text size may be from the one its em value asks for. JavaFX keeps a size given in em
     * to a tenth of a pixel, so it is exact only where the default text is the 12px the sizes were
     * written for, and up to 0.05px off elsewhere (the default is 13px on macOS).
     */
    private static final double TOLERANCE = 0.051;

    private SidebarMoreButton more;
    private ToggleButton navigator;
    private ToggleGroup group;
    private BorderPane root;

    /** The panels chosen from the context menu, in order. */
    private final List<String> chosen = new ArrayList<>();

    @BeforeEach
    void showSidebar() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            group = new ToggleGroup();
            navigator = new ToggleButton("ToggleButton");
            Region navigatorIcon = new Region();
            navigatorIcon.getStyleClass().addAll("icon", "navigator");
            navigator.setGraphic(navigatorIcon);
            navigator.setToggleGroup(group);

            more = new SidebarMoreButton();
            more.setToggleGroup(group);
            more.setHeading("LEGACY PANELS");
            // As the journal does: a choice opens the panel's tray, and More is selected for it.
            more.addPanel("Search", "search", () -> choose("Search"));
            more.addPanel("Navigator", "navigator", () -> choose("Navigator"));
            more.addPanel("Reasoner", "reasoner-icon", () -> choose("Reasoner"));

            VBox sidebar = new VBox(navigator, more);
            sidebar.getStyleClass().addAll("side-bar", "journal-side-bar");

            Region workspace = new Region();
            workspace.setStyle("-fx-background-color: #E6EBF3;");
            root = new BorderPane(workspace);
            root.setLeft(sidebar);
            Scene scene = new Scene(root, 360, 300);
            scene.getStylesheets().add(SidebarMoreButton.class
                    .getResource("/dev/ikm/komet/kview/mvvm/view/kview.css").toExternalForm());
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
    void pressingMoreOpensTheContextMenuAndLeavesMoreUnselected(FxRobot robot) {
        robot.clickOn(more);
        WaitForAsyncUtils.waitForFxEvents();

        assertTrue(more.getPanelsContextMenu().isShowing(), "the context menu is open");
        Node contextMenuRoot = more.getPanelsContextMenu().getScene().getRoot();
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "sidebar-more-button.png"));
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(contextMenuRoot).getImage(),
                Path.of("target", "sidebar-more-context-menu.png"));

        assertFalse(more.isSelected(), "More is selected only once a panel is chosen");
        assertEquals(List.of("LEGACY PANELS", "Search", "Navigator", "Reasoner"), contextMenuLines());

        // The context menu's text is 13px where the button's is 14px.
        Label name = (Label) contextMenuRows().get(1).lookup(".label");
        assertEquals(more.getFont().getSize() * 13 / 14, name.getFont().getSize(), TOLERANCE);

        Label heading = (Label) contextMenuRows().get(0).lookup(".label");
        assertEquals(more.getFont().getSize() * 10.5 / 14, heading.getFont().getSize(), TOLERANCE);

        // The context menu opens beside the button, past the sidebar's edge.
        double contextMenuLeft = more.getPanelsContextMenu().getAnchorX();      // the sheet's edge, without its shadow
        double sidebarRight = more.getParent().localToScreen(more.getParent().getBoundsInLocal()).getMaxX();
        assertTrue(contextMenuLeft >= sidebarRight,
                "the context menu is clear of the sidebar: " + contextMenuLeft + " vs " + sidebarRight);
    }

    @Test
    void choosingAPanelRunsItsActionAndClosesTheContextMenu(FxRobot robot) {
        robot.clickOn(more);
        WaitForAsyncUtils.waitForFxEvents();
        robot.clickOn(contextMenuRows().get(2));
        WaitForAsyncUtils.waitForFxEvents();

        assertEquals(List.of("Navigator"), chosen);
        assertFalse(more.getPanelsContextMenu().isShowing(), "a choice closes the context menu");
        assertTrue(more.isSelected(), "More is selected for the chosen panel");

        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "sidebar-more-button-selected.png"));
    }

    @Test
    void pressingTheSelectedMoreLetsItGoWithoutOpeningTheContextMenu(FxRobot robot) {
        robot.interact(() -> group.selectToggle(more));
        WaitForAsyncUtils.waitForFxEvents();

        robot.clickOn(more);
        WaitForAsyncUtils.waitForFxEvents();

        assertFalse(more.isSelected(), "the press lets More go");
        assertNull(group.getSelectedToggle());
        assertFalse(more.getPanelsContextMenu().isShowing(), "the context menu stays closed");
        assertEquals(List.of(), chosen);
    }

    @Test
    void pressingMoreWhileTheContextMenuIsOpenClosesIt(FxRobot robot) {
        robot.clickOn(more);
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(more.getPanelsContextMenu().isShowing());

        robot.clickOn(more);
        WaitForAsyncUtils.waitForFxEvents();

        assertFalse(more.getPanelsContextMenu().isShowing(), "the second press closes the context menu");
        assertFalse(more.isSelected());
    }

    @Test
    void anotherPanelsButtonStaysSelectedWhileTheContextMenuIsOpen(FxRobot robot) {
        robot.clickOn(navigator);
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(navigator.isSelected());

        robot.clickOn(more);
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(navigator.isSelected(), "opening the context menu closes nothing");

        robot.type(KeyCode.ESCAPE);
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(more.getPanelsContextMenu().isShowing(), "Escape closes the context menu");
        assertTrue(navigator.isSelected());
    }

    private void choose(String panel) {
        chosen.add(panel);
        group.selectToggle(more);
    }

    /** The context menu's rows, heading first. */
    private List<Node> contextMenuRows() {
        return List.copyOf(more.getPanelsContextMenu().getScene().getRoot().lookupAll(".menu-item"));
    }

    private List<String> contextMenuLines() {
        return contextMenuRows().stream()
                .map(row -> ((Label) row.lookup(".label")).getText())
                .toList();
    }
}
