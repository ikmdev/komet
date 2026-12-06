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

import dev.ikm.komet.kview.mvvm.view.journal.JournalTrayColumn;
import dev.ikm.komet.kview.mvvm.view.journal.JournalWindowItem;
import dev.ikm.komet.kview.mvvm.view.journal.JournalWindowItem.Glyph;
import dev.ikm.komet.kview.mvvm.view.journal.JournalWindowsPanel;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The journal's Windows panel ({@link JournalWindowsPanel}) in the tray column
 * ({@link JournalTrayColumn}) it shares with the trays of the sidebar's upper buttons: what the panel
 * lists and asks for, and how the column gives its height to the panel alone, to a tray alone, or
 * to both.
 */
@ExtendWith(ApplicationExtension.class)
class JournalWindowsPanelUTestFX {

    private static final double SCENE_HEIGHT = 640;
    private static final double TRAY_WIDTH = 360;
    private static final double TOLERANCE = 1;

    private final JournalWindowItem chronicLungDisease = item("Chronic lung disease", "Concept", Glyph.CONCEPT)
            .inView(true).focused(true).build();
    private final JournalWindowItem descriptionPattern = item("Description Pattern", "Pattern", Glyph.PATTERN)
            .inView(true).build();
    private final JournalWindowItem asthma = item("Asthma", "Concept", Glyph.CONCEPT).unpublished(true).build();
    private final JournalWindowItem assistant = item("Claude Assistant", "Card", Glyph.CARD).build();
    private final JournalWindowItem labResult = item("Hemoglobin", "Lab Result Layout", Glyph.CUSTOM).build();
    private final JournalWindowItem semantic = item("Asthma in Description Pattern", "Semantic", Glyph.SEMANTIC).build();
    private final JournalWindowItem newConcept = item("New Concept", "Concept", Glyph.CONCEPT).creating(true).build();

    private JournalWindowsPanel panel;
    private JournalTrayColumn column;
    /** Stands in for the container of the sidebar's trays: as wide as the tray open in it, or nothing. */
    private StackPane trays;
    private BorderPane root;

    private final List<JournalWindowItem> wentTo = new ArrayList<>();
    private final List<JournalWindowItem> closed = new ArrayList<>();

    @BeforeEach
    void showColumn() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            panel = new JournalWindowsPanel();
            panel.setOnGoTo(wentTo::add);
            panel.setOnClose(closed::add);
            panel.getItems().setAll(chronicLungDisease, descriptionPattern, asthma, assistant, labResult, semantic,
                    newConcept);

            trays = new StackPane();
            column = new JournalTrayColumn();
            column.setTop(trays);
            column.setBottom(panel);

            Region workspace = new Region();
            workspace.setStyle("-fx-background-color: #CAD3E2;");
            root = new BorderPane(workspace);
            root.setLeft(column);
            Scene scene = new Scene(root, 900, SCENE_HEIGHT);
            scene.getStylesheets().add(JournalWindowsPanel.class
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
    void windowsInViewAreListedFirstUnderTheirHeading(FxRobot robot) {
        robot.interact(() -> column.setBottomOpen(true));
        WaitForAsyncUtils.waitForFxEvents();
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "journal-windows-panel.png"));

        List<String> lines = ((Parent) panel.lookup(".window-list")).getChildrenUnmodifiable().stream()
                .map(node -> node instanceof Label heading ? heading.getText() : ((Label) node.lookup(".row-title")).getText())
                .toList();
        assertEquals(List.of("IN VIEW · 2", "Chronic lung disease", "Description Pattern",
                "ELSEWHERE ON THE JOURNAL · 5", "Asthma", "Claude Assistant", "Hemoglobin",
                "Asthma in Description Pattern", "New Concept"), lines);
        assertEquals("7", ((Label) panel.lookup(".count-pill")).getText());

        assertTrue(row("Chronic lung disease").getPseudoClassStates().contains(PseudoClass.getPseudoClass("focused-window")),
                "the window being worked in is marked");
        assertFalse(row("Asthma").getPseudoClassStates().contains(PseudoClass.getPseudoClass("focused-window")));
        assertTrue(row("New Concept").getPseudoClassStates().contains(PseudoClass.getPseudoClass("creating")));
        assertTrue(row("Asthma").lookup(".unpublished-dot").isVisible(), "unpublished changes show as a dot");
        assertFalse(row("Hemoglobin").lookup(".unpublished-dot").isVisible());
        assertEquals("Lab Result Layout", ((Label) row("Hemoglobin").lookup(".row-kind")).getText());
        assertEquals("Not saved", ((Label) row("New Concept").lookup(".row-kind")).getText());
    }

    @Test
    void pressingARowGoesToItsWindowAndItsCloseButtonClosesIt(FxRobot robot) {
        robot.interact(() -> column.setBottomOpen(true));
        WaitForAsyncUtils.waitForFxEvents();

        robot.clickOn(row("Asthma").lookup(".row-title"), MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(List.of(asthma), wentTo);
        assertEquals(List.of(), closed);

        // The row's buttons are there only while the pointer is over the row.
        assertFalse(row("Claude Assistant").lookup(".row-actions").isVisible());
        robot.moveTo(row("Claude Assistant").lookup(".row-title"));
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(row("Claude Assistant").lookup(".row-actions").isVisible());
        assertFalse(row("Claude Assistant").lookup(".row-kind").isVisible());
        robot.clickOn(row("Claude Assistant").lookup(".row-close-button"), MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(List.of(assistant), closed);
        assertEquals(List.of(asthma), wentTo, "closing a window does not go to it");
    }

    @Test
    void theColumnGivesItsHeightToWhatIsOpen(FxRobot robot) {
        assertEquals(0, column.getWidth(), TOLERANCE, "nothing open: the column takes no room");

        // The panel alone: the whole height, at the width it asks for.
        robot.interact(() -> column.setBottomOpen(true));
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(SCENE_HEIGHT, panel.getHeight(), TOLERANCE);
        assertEquals(320, panel.getWidth(), TOLERANCE);

        // A tray opens above it: the two share the height, and the panel takes the tray's width.
        Region tray = new Region();
        tray.setPrefWidth(TRAY_WIDTH);
        robot.interact(() -> {
            trays.getChildren().add(tray);
            column.setTopPanelWidth(TRAY_WIDTH);
        });
        WaitForAsyncUtils.waitForFxEvents();
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "journal-windows-panel-stacked.png"));
        Node divider = column.lookup(".tray-split-divider");
        assertTrue(divider.isVisible());
        assertEquals(TRAY_WIDTH, panel.getWidth(), TOLERANCE);
        assertEquals(SCENE_HEIGHT, trays.getHeight() + divider.getLayoutBounds().getHeight() + panel.getHeight(), TOLERANCE);
        assertTrue(panel.getHeight() <= SCENE_HEIGHT / 2, "the panel takes what its list needs, up to half");
        assertTrue(panel.getHeight() > 200, "the panel has room for its list: " + panel.getHeight());

        // Dragging the divider up gives the panel that much more.
        double before = panel.getHeight();
        robot.moveTo(divider).press(MouseButton.PRIMARY).moveBy(0, -80).release(MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(before + 80, panel.getHeight(), TOLERANCE);
        assertEquals(SCENE_HEIGHT, trays.getHeight() + divider.getLayoutBounds().getHeight() + panel.getHeight(), TOLERANCE);

        // The panel closes: the tray has the whole height again.
        robot.interact(() -> column.setBottomOpen(false));
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(panel.isVisible());
        assertFalse(divider.isVisible());
        assertEquals(SCENE_HEIGHT, trays.getHeight(), TOLERANCE);
        assertEquals(TRAY_WIDTH, column.getWidth(), TOLERANCE);
    }

    private Node row(String title) {
        return panel.lookupAll(".window-row").stream()
                .filter(row -> title.equals(((Label) row.lookup(".row-title")).getText()))
                .findFirst()
                .orElseThrow();
    }

    /** A window out of view, with nothing to mark it, for a test to say what is different about it. */
    private static JournalWindowItem.Builder item(String title, String kind, Glyph glyph) {
        return JournalWindowItem.builder(UUID.randomUUID()).title(title).kind(kind).glyph(glyph);
    }
}
