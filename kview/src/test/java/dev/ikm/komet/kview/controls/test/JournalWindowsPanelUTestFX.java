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
import dev.ikm.komet.kview.mvvm.view.journal.PanelMinimizeButton;
import dev.ikm.komet.layout.alert.KlQuestionMark;
import javafx.css.PseudoClass;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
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
 * lists, draws on its map and asks for, and how the column gives its height to the panel alone, to a tray alone, or
 * to both.
 */
@ExtendWith(ApplicationExtension.class)
class JournalWindowsPanelUTestFX {

    private static final double SCENE_HEIGHT = 640;
    private static final double TRAY_WIDTH = 360;
    private static final double TOLERANCE = 1;
    private static final double JOURNAL_WIDTH = 5184;
    private static final double JOURNAL_HEIGHT = 3240;
    private static final double VISIBLE_WIDTH = 1500;
    private static final double VISIBLE_HEIGHT = 900;

    private final JournalWindowItem chronicLungDisease = item("Chronic lung disease", "Concept", Glyph.CONCEPT)
            .inView(true).focused(true).bounds(new BoundingBox(24, 24, 672, 1032)).build();
    private final JournalWindowItem descriptionPattern = item("Description Pattern", "Pattern", Glyph.PATTERN)
            .inView(true).bounds(new BoundingBox(720, 24, 672, 800)).build();
    private final JournalWindowItem asthma = item("Asthma", "Concept", Glyph.CONCEPT)
            .unpublished(true).bounds(new BoundingBox(2000, 300, 672, 1032)).build();
    private final JournalWindowItem assistant = item("Claude Assistant", "Card", Glyph.CARD)
            .bounds(new BoundingBox(3200, 1400, 500, 700)).build();
    private final JournalWindowItem labResult = item("Hemoglobin", "Lab Result Layout", Glyph.CUSTOM)
            .bounds(new BoundingBox(1500, 1800, 672, 600)).build();
    private final JournalWindowItem semantic = item("Asthma in Description Pattern", "Semantic", Glyph.SEMANTIC)
            .bounds(new BoundingBox(400, 1900, 672, 500)).build();
    private final JournalWindowItem newConcept = item("New Concept", "Concept", Glyph.CONCEPT)
            .creating(true).bounds(new BoundingBox(4300, 200, 672, 1032)).build();

    private JournalWindowsPanel panel;
    private JournalTrayColumn column;
    /** Stands in for the container of the sidebar's trays: as wide as the tray open in it, or nothing. */
    private StackPane trays;
    private BorderPane root;

    private final List<JournalWindowItem> wentTo = new ArrayList<>();
    private final List<JournalWindowItem> closed = new ArrayList<>();
    private final List<Point2D> pannedTo = new ArrayList<>();

    @BeforeEach
    void showColumn() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            panel = new JournalWindowsPanel();
            panel.setOnGoTo(wentTo::add);
            panel.setOnClose(closed::add);
            // As the journal does, the part on screen goes where the map asks.
            panel.setOnPanTo(corner -> {
                pannedTo.add(corner);
                panel.setVisibleJournalBounds(new BoundingBox(corner.getX(), corner.getY(), VISIBLE_WIDTH, VISIBLE_HEIGHT));
            });
            panel.setJournalWidth(JOURNAL_WIDTH);
            panel.setJournalHeight(JOURNAL_HEIGHT);
            panel.setVisibleJournalBounds(new BoundingBox(0, 0, VISIBLE_WIDTH, VISIBLE_HEIGHT));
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
    void aWindowThatWaitsForAnAnswerIsMarkedInTheListAndOnTheMap(FxRobot robot) {
        robot.interact(() -> {
            column.setBottomOpen(true);
            panel.getItems().set(3, JournalWindowItem.builder(assistant.id()).title(assistant.title()).kind(assistant.kind())
                    .glyph(assistant.glyph()).bounds(assistant.bounds()).question("Discard 3 edits?").build());
        });
        WaitForAsyncUtils.waitForFxEvents();
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "journal-windows-panel-question.png"));

        KlQuestionMark mark = (KlQuestionMark) row("Claude Assistant").lookup(".card-question-mark");
        assertTrue(mark.isVisible());
        assertEquals("Waiting for your answer: Discard 3 edits?", mark.getTooltip().getText());
        assertFalse(row("Hemoglobin").lookup(".card-question-mark").isVisible());

        Node block = block("Claude Assistant\nWaiting for your answer: Discard 3 edits?");
        assertTrue(block.lookup(".card-question-mark").isVisible());
        assertFalse(block("Hemoglobin").lookup(".card-question-mark").isVisible());
        robot.clickOn(block);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(1, wentTo.size(), "a press on the mark is a press on the block");
        assertEquals("Discard 3 edits?", wentTo.getFirst().question());

        robot.interact(() -> panel.getItems().set(3, assistant));
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(row("Claude Assistant").lookup(".card-question-mark").isVisible(), "answered, the mark goes");
        assertFalse(block("Claude Assistant").lookup(".card-question-mark").isVisible());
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
    void theMapDrawsEachWindowWhereItIsAndAsksToGoAndToPan(FxRobot robot) {
        robot.interact(() -> column.setBottomOpen(true));
        WaitForAsyncUtils.waitForFxEvents();

        // The journal keeps its proportions, and a window's block is where the window is on it.
        Region map = (Region) panel.lookup(".journal-map");
        Region journal = (Region) map.lookup(".map-journal");
        double scale = journal.getWidth() / JOURNAL_WIDTH;
        assertEquals(journal.getWidth() * JOURNAL_HEIGHT / JOURNAL_WIDTH, journal.getHeight(), TOLERANCE);
        assertEquals(7, map.lookupAll(".map-block").size());
        Node asthmaBlock = block("Asthma");
        assertEquals(journal.getLayoutX() + 2000 * scale, asthmaBlock.getLayoutX(), TOLERANCE);
        assertEquals(journal.getLayoutY() + 300 * scale, asthmaBlock.getLayoutY(), TOLERANCE);
        assertEquals(672 * scale, asthmaBlock.getLayoutBounds().getWidth(), TOLERANCE);
        assertEquals(1032 * scale, asthmaBlock.getLayoutBounds().getHeight(), TOLERANCE);
        assertTrue(block("Chronic lung disease").getPseudoClassStates().contains(PseudoClass.getPseudoClass("focused-window")));
        assertTrue(block("New Concept").getPseudoClassStates().contains(PseudoClass.getPseudoClass("creating")));
        Node outline = map.lookup(".map-viewport-outline");
        assertEquals(journal.getLayoutX(), outline.getLayoutX(), TOLERANCE);
        assertEquals(VISIBLE_WIDTH * scale, outline.getLayoutBounds().getWidth(), TOLERANCE);
        assertEquals(VISIBLE_HEIGHT * scale, outline.getLayoutBounds().getHeight(), TOLERANCE);

        // A row and its block point at each other.
        robot.moveTo(row("Hemoglobin").lookup(".row-title"));
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(block("Hemoglobin").getPseudoClassStates().contains(PseudoClass.getPseudoClass("highlighted")));
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "journal-windows-panel-map.png"));
        robot.moveTo(asthmaBlock);
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(block("Hemoglobin").getPseudoClassStates().contains(PseudoClass.getPseudoClass("highlighted")));
        assertTrue(row("Asthma").getPseudoClassStates().contains(PseudoClass.getPseudoClass("map-hover")));

        // A click on a block goes to its window, and moves nothing.
        robot.clickOn(asthmaBlock, MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(List.of(asthma), wentTo);
        assertEquals(List.of(), pannedTo);

        // A press on the journal outside the part on screen brings that part there, by its middle.
        double journalPixel = 1 / scale;
        Point2D empty = journal.localToScreen(2600 * scale, 2600 * scale);
        robot.clickOn(empty, MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(1, pannedTo.size());
        assertEquals(2600 - VISIBLE_WIDTH / 2, pannedTo.getLast().getX(), journalPixel);
        assertEquals(2600 - VISIBLE_HEIGHT / 2, pannedTo.getLast().getY(), journalPixel);
        assertEquals(journal.getLayoutX() + pannedTo.getLast().getX() * scale, outline.getLayoutX(), TOLERANCE);

        // Dragging the rectangle moves the part on screen as far as the pointer goes.
        Point2D before = pannedTo.getLast();
        robot.moveTo(outline).press(MouseButton.PRIMARY).moveBy(-40, -30).release(MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(before.getX() - 40 / scale, pannedTo.getLast().getX(), journalPixel);
        assertEquals(before.getY() - 30 / scale, pannedTo.getLast().getY(), journalPixel);
        assertEquals(List.of(asthma), wentTo, "dragging over the map goes to no window");

        // The arrow folds the map away, leaving its strip, and brings it back.
        double listHeight = ((Region) panel.lookup(".window-scroll")).getHeight();
        robot.clickOn("#journalWindowsMapFold", MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(map.isVisible());
        assertEquals(listHeight + map.prefHeight(map.getWidth()), ((Region) panel.lookup(".window-scroll")).getHeight(),
                TOLERANCE, "the list takes the map's room");
        robot.clickOn("#journalWindowsMapFold", MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(map.isVisible());
        assertEquals(listHeight, ((Region) panel.lookup(".window-scroll")).getHeight(), TOLERANCE);
    }

    @Test
    void whileTheMapIsOnTheJournalThePanelKeepsOnlyItsStrip(FxRobot robot) {
        robot.interact(() -> column.setBottomOpen(true));
        WaitForAsyncUtils.waitForFxEvents();
        Region map = (Region) panel.lookup(".journal-map");
        Node fold = panel.lookup("#journalWindowsMapFold");
        Node place = panel.lookup("#journalWindowsMapPlace");
        Node where = panel.lookup(".map-place");
        PseudoClass onJournal = PseudoClass.getPseudoClass("on-journal");
        assertTrue(map.isVisible(), "by itself the panel has the map");
        assertFalse(where.isVisible());
        assertFalse(place.getPseudoClassStates().contains(onJournal));
        double listHeight = ((Region) panel.lookup(".window-scroll")).getHeight();

        // The map goes to the journal: no map here, nor the arrow that folds it, and the strip says where it is.
        robot.clickOn(place, MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(panel.isMapOnJournal());
        assertFalse(map.isVisible());
        assertFalse(fold.isVisible());
        assertTrue(where.isVisible());
        assertEquals("On the journal", ((Label) where).getText());
        assertTrue(place.getPseudoClassStates().contains(onJournal));
        assertEquals(listHeight + map.prefHeight(map.getWidth()), ((Region) panel.lookup(".window-scroll")).getHeight(),
                TOLERANCE, "the list takes the map's room");
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "journal-windows-panel-map-on-journal.png"));

        // A block of the map on the journal marks its row here, as a block of the panel's own map does.
        robot.interact(() -> panel.setJournalMapHoveredId(asthma.id()));
        assertTrue(row("Asthma").getPseudoClassStates().contains(PseudoClass.getPseudoClass("map-hover")));
        robot.interact(() -> panel.setJournalMapHoveredId(null));
        assertFalse(row("Asthma").getPseudoClassStates().contains(PseudoClass.getPseudoClass("map-hover")));
        robot.interact(() -> panel.setJournalMapHoveredId(labResult.id()));
        assertTrue(row("Hemoglobin").getPseudoClassStates().contains(PseudoClass.getPseudoClass("map-hover")));

        // The same button brings the map back here, shown, however it was folded when it left.
        robot.interact(() -> panel.setMapOpen(false));
        robot.clickOn(place, MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(panel.isMapOnJournal());
        assertTrue(map.isVisible());
        assertTrue(fold.isVisible());
        assertFalse(where.isVisible());
        assertFalse(place.getPseudoClassStates().contains(onJournal));
        assertFalse(row("Hemoglobin").getPseudoClassStates().contains(PseudoClass.getPseudoClass("map-hover")),
                "what the map on the journal pointed at is no longer marked");
        assertEquals(listHeight, ((Region) panel.lookup(".window-scroll")).getHeight(), TOLERANCE);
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

    @Test
    void shadowsShowWhichLevelIsOverWhich(FxRobot robot) {
        Region edgeShadow = (Region) column.lookup(".tray-edge-shadow");
        Region castShadow = (Region) column.lookup(".tray-cast-shadow");
        Region sidebarShadow = (Region) column.lookup(".sidebar-cast-shadow");

        // Nothing open: the sidebar's deeper shadow falls straight onto the workspace.
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "journal-tray-column-shadows-closed.png"));
        assertFalse(edgeShadow.isVisible(), "nothing open: the column casts nothing");
        assertFalse(castShadow.isVisible());
        assertTrue(sidebarShadow.isVisible());
        assertTrue(sidebarShadow.isMouseTransparent());
        assertEquals(0, sidebarShadow.getLayoutX(), TOLERANCE);
        assertEquals(13, sidebarShadow.getWidth(), TOLERANCE);
        assertEquals(SCENE_HEIGHT, sidebarShadow.getHeight(), TOLERANCE);
        assertEquals(sidebarShadow, column.getChildrenUnmodifiable().getFirst(), "a tray sliding in covers it");

        // The panel alone: the lighter shadow over its left edge, and again past its right edge, over the
        // workspace. The panel covers where the sidebar's deeper shadow was.
        robot.interact(() -> column.setBottomOpen(true));
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(sidebarShadow.isVisible());
        assertTrue(edgeShadow.isVisible());
        assertTrue(castShadow.isVisible());
        assertEquals(0, edgeShadow.getLayoutX(), TOLERANCE);
        assertEquals(8, edgeShadow.getWidth(), TOLERANCE);
        assertEquals(SCENE_HEIGHT, edgeShadow.getHeight(), TOLERANCE);
        assertEquals(column.getWidth(), castShadow.getLayoutX(), TOLERANCE);
        assertEquals(8, castShadow.getWidth(), TOLERANCE);
        assertEquals(SCENE_HEIGHT, castShadow.getHeight(), TOLERANCE);
        assertEquals(List.of(edgeShadow, castShadow), column.getChildrenUnmodifiable()
                .subList(column.getChildrenUnmodifiable().size() - 2, column.getChildrenUnmodifiable().size()),
                "the shadows lie over the panels");

        // A press on the edge of a row, under the shadow, still reaches the row.
        Node asthmaRow = row("Asthma");
        robot.clickOn(asthmaRow.localToScreen(5, asthmaRow.getLayoutBounds().getHeight() / 2), MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(List.of(asthma), wentTo);

        // A tray opens above the panel: the shadows still run the column's whole height, at its new width.
        Region tray = new Region();
        tray.setPrefWidth(TRAY_WIDTH);
        tray.setStyle("-fx-background-color: white;");
        robot.interact(() -> {
            trays.getChildren().add(tray);
            column.setTopPanelWidth(TRAY_WIDTH);
        });
        WaitForAsyncUtils.waitForFxEvents();
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "journal-tray-column-shadows.png"));
        assertEquals(SCENE_HEIGHT, edgeShadow.getHeight(), TOLERANCE);
        assertEquals(TRAY_WIDTH, castShadow.getLayoutX(), TOLERANCE);

        // A tray part of the way in, narrower than the sidebar's deeper shadow: what it does not cover
        // of that shadow is still on the workspace, and its own edge shadow is no wider than it is.
        robot.interact(() -> {
            column.setBottomOpen(false);
            column.setTopPanelWidth(0);
            tray.setPrefWidth(5);
        });
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(sidebarShadow.isVisible());
        assertEquals(5, edgeShadow.getWidth(), TOLERANCE);
        assertEquals(5, castShadow.getLayoutX(), TOLERANCE);

        // Everything closes: only the sidebar's shadow is left on the workspace.
        robot.interact(() -> trays.getChildren().clear());
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(edgeShadow.isVisible());
        assertFalse(castShadow.isVisible());
        assertTrue(sidebarShadow.isVisible());
    }

    @Test
    void aPanelsMinimizeButtonIsThereOnlyWhileThePointerIsOverThePanel(FxRobot robot) {
        List<String> minimized = new ArrayList<>();
        Region tray = new Region();
        tray.setPrefWidth(TRAY_WIDTH);
        tray.setStyle("-fx-background-color: white;");
        robot.interact(() -> {
            trays.getChildren().add(tray);
            column.setTopPanelWidth(TRAY_WIDTH);
            column.setBottomOpen(true);
            column.setOnMinimizeTop(() -> minimized.add("tray"));
            panel.setOnMinimize(() -> minimized.add("windows"));
        });
        WaitForAsyncUtils.waitForFxEvents();
        PanelMinimizeButton trayButton = (PanelMinimizeButton) column.lookup("#trayMinimizeButton");
        Node trayCorner = column.lookup(".tray-minimize-corner");
        PanelMinimizeButton panelButton = (PanelMinimizeButton) panel.lookup("#journalWindowsMinimize");

        // A tray that takes no button has none, wherever the pointer is.
        robot.moveTo(tray);
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(trayCorner.isVisible());

        // The pointer over the workspace: neither panel shows its button.
        robot.interact(() -> column.setTopMinimizable(true));
        robot.moveTo(root.getCenter());
        robot.sleep(400);
        assertTrue(trayCorner.isVisible());
        assertFalse(trayButton.isShown());
        assertFalse(panelButton.isShown());
        assertEquals(0, trayButton.getOpacity(), 0.01);
        assertEquals(0, panelButton.getOpacity(), 0.01);

        // Over the tray: its button comes up in its top right corner, and the Windows panel's does not.
        robot.moveTo(tray);
        robot.sleep(400);
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "journal-panel-minimize-tray.png"));
        assertTrue(trayButton.isShown());
        assertFalse(panelButton.isShown());
        assertEquals(1, trayButton.getOpacity(), 0.01);
        assertEquals(0, panelButton.getOpacity(), 0.01);
        // The stylesheet puts it 11 down from the tray's top and 14 in from its right edge.
        Bounds inColumn = column.sceneToLocal(trayButton.localToScene(trayButton.getBoundsInLocal()));
        assertEquals(TRAY_WIDTH - 14, inColumn.getMaxX(), TOLERANCE);
        assertEquals(11, inColumn.getMinY(), TOLERANCE);
        assertEquals(26, trayButton.getWidth(), TOLERANCE);

        // On the button itself, which lies over the tray, it stays; a press asks to minimize the tray.
        robot.moveTo(trayButton);
        robot.sleep(400);
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "journal-panel-minimize-tray-pointed.png"));
        assertTrue(trayButton.isShown());
        robot.clickOn(trayButton);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(List.of("tray"), minimized);

        // Over the Windows panel: its own button, at the end of its header, and the tray's goes.
        robot.moveTo(panel);
        robot.sleep(400);
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "journal-panel-minimize-windows.png"));
        assertTrue(panelButton.isShown());
        assertFalse(trayButton.isShown());
        assertEquals(1, panelButton.getOpacity(), 0.01);
        assertEquals(0, trayButton.getOpacity(), 0.01);
        Node more = panel.lookup("#journalWindowsMore");
        assertEquals(more.getBoundsInParent().getMaxX() + 2, panelButton.getBoundsInParent().getMinX(), TOLERANCE,
                "after the header's More button");
        robot.clickOn(panelButton);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(List.of("tray", "windows"), minimized);

        // A tray part of the way in, too narrow to hold the button: there is none, so it cannot lie
        // over the sidebar.
        robot.interact(() -> {
            column.setTopPanelWidth(0);
            tray.setPrefWidth(30);
        });
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(trayCorner.isVisible());
    }

    private Node row(String title) {
        return panel.lookupAll(".window-row").stream()
                .filter(row -> title.equals(((Label) row.lookup(".row-title")).getText()))
                .findFirst()
                .orElseThrow();
    }

    /** The block of the window with that title on the panel's map. */
    private Node block(String title) {
        return panel.lookupAll(".map-block").stream()
                .filter(block -> title.equals(block.getAccessibleText()))
                .findFirst()
                .orElseThrow();
    }

    /** A window out of view, with nothing to mark it, for a test to say what is different about it. */
    private static JournalWindowItem.Builder item(String title, String kind, Glyph glyph) {
        return JournalWindowItem.builder(UUID.randomUUID()).title(title).kind(kind).glyph(glyph);
    }
}
