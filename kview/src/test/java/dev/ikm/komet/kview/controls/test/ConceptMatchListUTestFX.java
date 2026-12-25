package dev.ikm.komet.kview.controls.test;

import dev.ikm.komet.kview.controls.ConceptMatchList;
import dev.ikm.komet.kview.controls.ConceptMatchList.Lineage;
import dev.ikm.komet.kview.controls.ConceptMatchList.Match;
import dev.ikm.komet.kview.controls.KLConceptNavigatorControl;
import javafx.event.Event;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.MenuItem;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.Tooltip;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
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
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The flat list of the concepts that match the concept navigator's "Show" filter, filled by hand
 * as its owner would fill it: what it shows for what it is given, and what it reports back.
 */
@ExtendWith(ApplicationExtension.class)
class ConceptMatchListUTestFX {

    private static final String COMPONENT_PATH = "Phenomenon › … › Concept model object attribute › Component";

    private FxRobot robot = new FxRobot();
    private ConceptMatchList list;

    @BeforeEach
    void setup() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            list = new ConceptMatchList();
            list.setPathProvider(match -> match.nid() < 5 ? COMPONENT_PATH : "Phenomenon › Observable Entity");
            list.getMatches().setAll(
                    new Match(1, "(Agaricus bisporus+Pleurotus ostreatus+Lentinula edodes)"),
                    new Match(2, "(Diffusion capacity/Alveolar volume)"),
                    new Match(3, "(Dog dander+Cat epithelium+Horse dander)"),
                    new Match(4, "(View AP"),
                    new Match(5, "Diameter.hilum-cortex.mean | Fetus | OB ultrasound"),
                    new Match(6, "Diameter.inner orbital"));
            VBox root = new VBox(list);
            VBox.setVgrow(list, javafx.scene.layout.Priority.ALWAYS);
            root.setStyle("-fx-background-color: #E7EBF1;");
            Scene scene = new Scene(root, 448, 380);
            scene.getStylesheets().add(KLConceptNavigatorControl.class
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
    void theListStartsAsWideAsTheTreeAndNarrowsWithItsTray() {
        assertEquals(470, list.prefWidth(-1), "the concept navigator tree's width before the user resizes its tray");

        robot.interact(() -> list.getScene().getWindow().setWidth(300));
        assertEquals(300, list.getWidth(), "a narrower tray narrows the list; the list does not hold the panel open");
    }

    @Test
    void everyMatchIsARowWithItsNameAndItsPath() {
        List<ListCell<?>> rows = filledRows();
        assertEquals(6, rows.size());
        assertEquals("(Agaricus bisporus+Pleurotus ostreatus+Lentinula edodes)", textOf(rows.getFirst(), ".match-name"));
        assertEquals(COMPONENT_PATH, textOf(rows.getFirst(), ".match-path"));
        assertEquals("Phenomenon › Observable Entity", textOf(rows.getLast(), ".match-path"));
        assertEquals("A–Z", summary(), "the header says the order; the count is for the row over the list");
        assertEquals(OverrunStyle.LEADING_WORD_ELLIPSIS,
                ((Label) robot.from(rows.getFirst()).lookup(".match-path").query()).getTextOverrun(),
                "a path too long for its row is cut at its start, so the parent at its end stays");
        robot.moveTo(rows.get(1));
        capture("concept-match-list", list);
    }

    @Test
    void selectingAMatchGoesToItsRowAmongItsNeighbours() {
        showFortyMatches();
        List<Boolean> found = new ArrayList<>();

        robot.interact(() -> found.add(list.selectMatch(30)));
        assertEquals(List.of(true), found);
        ListCell<?> row = rowOf(30);
        assertTrue(row.isSelected());
        assertTrue(rowOf(29).localToScene(0, 0).getY() >= list.localToScene(0, 0).getY(),
                "the row before it is in view too: the row is not scrolled to the very top");
        assertEquals(40, robot.lookup(".match-list-rows").queryListView().getItems().size(), "every match is still a row");
        assertTrue(robot.lookup(".match-list-rows").query().isFocused(), "the list takes the focus, as the tree does");
        capture("concept-match-list-selected", list);

        // A concept the list does not have changes nothing.
        robot.interact(() -> found.add(list.selectMatch(999)));
        assertEquals(List.of(true, false), found);
        assertTrue(rowOf(30).isSelected());
    }

    @Test
    void highlightingAMatchMarksItsRowWithoutSelectingIt() {
        showFortyMatches();
        List<Boolean> found = new ArrayList<>();

        robot.interact(() -> found.add(list.highlightMatch(25)));
        assertEquals(List.of(true), found);
        ListCell<?> row = rowOf(25);
        assertFalse(row.isSelected());
        assertEquals(Color.web("#00BD63"), plateOf(row).getBackground().getFills().getFirst().getFill(),
                "the green the tree marks a concept a search result points at");
        capture("concept-match-list-highlighted", list);

        // Going to a concept takes the mark away; so does clearing it.
        robot.interact(() -> list.selectMatch(26));
        assertEquals(Color.web("#CFD8E4"), plateOf(rowOf(25)).getBackground().getFills().getFirst().getFill());
        robot.interact(() -> list.highlightMatch(25));
        robot.interact(list::clearHighlight);
        assertEquals(Color.web("#CFD8E4"), plateOf(rowOf(25)).getBackground().getFills().getFirst().getFill());

        robot.interact(() -> found.add(list.highlightMatch(999)));
        assertEquals(List.of(true, false), found);
    }

    @Test
    void aMessageStandsInForTheRowsWhileTheMatchesAreRead() {
        robot.interact(() -> list.setMessage("Reading the matching concepts…"));
        Label message = robot.lookup(".match-list-message").query();
        assertTrue(message.isVisible());
        assertEquals("Reading the matching concepts…", message.getText());
        assertFalse(robot.lookup(".match-list-rows").query().isVisible());
        assertEquals("", summary());

        // Told that the message is about work under way, the list turns a spinner before it.
        assertTrue(robot.lookup(".match-list-message > .busy-spinner").tryQuery().isEmpty());
        robot.interact(() -> list.setBusy(true));
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(robot.lookup(".match-list-message > .busy-spinner").query().isVisible());
        capture("concept-match-list-busy", list);
        robot.interact(() -> list.setBusy(false));
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(robot.lookup(".match-list-message > .busy-spinner").tryQuery().isEmpty());

        robot.interact(() -> list.setMessage(null));
        assertFalse(message.isVisible());
        assertEquals(6, filledRows().size());
    }

    @Test
    void showInTreeReportsTheConceptOfItsRow() {
        List<Long> shown = new ArrayList<>();
        robot.interact(() -> list.setOnShowInTree(match -> shown.add(match.nid())));

        // The link is on a row only while the pointer is.
        ListCell<?> row = filledRows().get(2);
        Node link = robot.from(row).lookup(".match-show-in-tree").query();
        assertFalse(link.isVisible());
        robot.moveTo(row);
        assertTrue(link.isVisible());
        robot.clickOn(link);
        assertEquals(List.of(3L), shown);
    }

    @Test
    void aRowActsAsARowOfTheTreeDoes() {
        List<String> done = new ArrayList<>();
        ContextMenu menu = new ContextMenu(new MenuItem("Open in workspace"));
        robot.interact(() -> {
            list.setOnOpen(match -> done.add("open " + match.nid()));
            list.setOnOpenAlternative(match -> done.add("open the other way " + match.nid()));
            list.setOnDragStarted((match, _) -> done.add("drag " + match.nid()));
            list.setContextMenuProvider(match -> {
                done.add("menu " + match.nid());
                return menu;
            });
        });

        robot.doubleClickOn(filledRows().get(4));
        assertEquals(List.of("open 5"), done);

        robot.press(KeyCode.ALT).doubleClickOn(filledRows().get(1)).release(KeyCode.ALT);
        assertEquals(List.of("open 5", "open the other way 2"), done);

        // The request for a menu is raised by hand: the robot's right click does not raise it.
        ListCell<?> menuRow = filledRows().get(2);
        Point2D onScreen = menuRow.localToScreen(20, 20);
        robot.interact(() -> Event.fireEvent(menuRow, new ContextMenuEvent(ContextMenuEvent.CONTEXT_MENU_REQUESTED,
                20, 20, onScreen.getX(), onScreen.getY(), false, null)));
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(List.of("open 5", "open the other way 2", "menu 3"), done);
        assertTrue(menu.isShowing());
        robot.interact(menu::hide);

        robot.drag(filledRows().get(3)).moveBy(40, 30).drop();
        assertEquals(List.of("open 5", "open the other way 2", "menu 3", "drag 4"), done);
    }

    @Test
    void aListLongerThanItsRoomScrollsWithTheSlimScrollbar() {
        showFortyMatches();
        robot.interact(() -> list.setPathProvider(_ -> "… › Product containing enoxaparin › Parenteral form enoxaparin › Enoxaparin only product in parenteral dose form"));
        WaitForAsyncUtils.waitForFxEvents();
        ScrollBar scrollBar = robot.lookup(".match-list-rows .scroll-bar:vertical").queryAs(ScrollBar.class);
        assertTrue(scrollBar.isVisible());
        assertEquals(8, scrollBar.getWidth(), "the width of the scrollbars of the KL windows");
        assertEquals(0, robot.lookup(".match-list-rows .scroll-bar:vertical .increment-button").queryAs(Region.class).getHeight(),
                "no arrow buttons");
        capture("concept-match-list-scrolling", list);
    }

    @Test
    void theTooltipOfARowIsTheWholePathToItsConcept() {
        robot.interact(() -> list.setLineageProvider(match -> new Lineage(
                List.of("Phenomenon", "Object", "Physical object", "Device", "Medical Devices", "Clinical Chemistry",
                        "Bromcresol Green Dye-Binding, Albumin"),
                match.nid() == 5 ? 1 : 0)));
        ListCell<?> row = filledRows().get(4);
        Tooltip tooltip = row.getTooltip();
        Point2D onScreen = row.localToScreen(90, 40);
        robot.interact(() -> tooltip.show(row, onScreen.getX(), onScreen.getY()));
        WaitForAsyncUtils.waitForFxEvents();

        Node content = tooltip.getScene().getRoot();
        List<String> names = robot.from(content).lookup(".match-lineage-name").queryAllAs(Label.class).stream()
                .sorted((first, second) -> Double.compare(first.localToScene(0, 0).getY(), second.localToScene(0, 0).getY()))
                .map(Label::getText).toList();
        assertEquals(List.of("Phenomenon", "Object", "Physical object", "Device", "Medical Devices", "Clinical Chemistry",
                "Bromcresol Green Dye-Binding, Albumin", "Diameter.hilum-cortex.mean | Fetus | OB ultrasound"), names,
                "from the top of the tree down to the concept itself");
        assertEquals("Also under 1 other parent",
                robot.from(content).lookup(".match-lineage-others").queryAs(Label.class).getText());
        capture("concept-match-list-tooltip", content);
        robot.interact(tooltip::hide);

        // A concept with no other parent has no line about them.
        Tooltip plain = filledRows().get(1).getTooltip();
        robot.interact(() -> plain.show(row, onScreen.getX(), onScreen.getY()));
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(robot.from(plain.getScene().getRoot()).lookup(".match-lineage-others").queryAll().isEmpty());
        robot.interact(plain::hide);
    }

    @Test
    void theTooltipKeepsItsLookWhenItIsNotStyledThroughItsRow() {
        // JavaFX styles a tooltip a hover brings through the hovered row only while it remembers the row, which it
        // stops doing right after showing the tooltip. Shown on the window, as here, the tooltip has no such row
        // from JavaFX at all: it has its look only because it takes its styles through its row itself.
        robot.interact(() -> list.setLineageProvider(_ -> new Lineage(List.of("Phenomenon", "Observable Entity"), 0)));
        ListCell<?> row = filledRows().get(1);
        Tooltip tooltip = row.getTooltip();
        Point2D onScreen = row.localToScreen(90, 40);
        robot.interact(() -> tooltip.show(row.getScene().getWindow(), onScreen.getX(), onScreen.getY()));
        WaitForAsyncUtils.waitForFxEvents();

        // The tooltip's label is what carries its plate.
        Region plate = tooltip.getScene().getRoot().lookupAll(".match-lineage-tooltip").stream()
                .filter(Label.class::isInstance).map(Region.class::cast).findFirst().orElseThrow();
        assertEquals(Color.WHITE, plate.getBackground().getFills().getLast().getFill(), "the light plate, not the default dark one");
        Label title = (Label) tooltip.getScene().getRoot().lookup(".match-lineage-title");
        assertEquals(10, title.getFont().getSize(), "the title in its own size");
        robot.interact(tooltip::hide);
    }

    private List<ListCell<?>> filledRows() {
        WaitForAsyncUtils.waitForFxEvents();
        return robot.lookup(".match-list-rows .list-cell").queryAll().stream()
                .<ListCell<?>>map(node -> (ListCell<?>) node)
                .filter(cell -> !cell.isEmpty())
                .sorted((first, second) -> Integer.compare(first.getIndex(), second.getIndex()))
                .toList();
    }

    /** More matches than the list has room for, with nids 1 to 40 in the order listed. */
    private void showFortyMatches() {
        robot.interact(() -> {
            List<Match> matches = new ArrayList<>();
            for (int index = 1; index <= 40; index++) {
                matches.add(new Match(index, index + " ML ENX sodium 100 MG/ML Prefilled Syringe"));
            }
            list.getMatches().setAll(matches);
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    /** The row in view that shows the match with this nid. */
    private ListCell<?> rowOf(long nid) {
        return filledRows().stream()
                .filter(cell -> ((Match) cell.getItem()).nid() == nid)
                .findFirst().orElseThrow();
    }

    private Region plateOf(ListCell<?> row) {
        return robot.from(row).lookup(".match-row").queryAs(Region.class);
    }

    private String textOf(Node row, String selector) {
        return ((Label) robot.from(row).lookup(selector).query()).getText();
    }

    private String summary() {
        WaitForAsyncUtils.waitForFxEvents();
        return ((Label) robot.lookup(".match-list-summary").query()).getText();
    }

    /** A picture of the list under kview/target, to compare against the mockup by eye. */
    private void capture(String name, Node node) {
        WaitForAsyncUtils.waitForFxEvents();
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(node).getImage(),
                Path.of("target", name + ".png"));
    }
}
