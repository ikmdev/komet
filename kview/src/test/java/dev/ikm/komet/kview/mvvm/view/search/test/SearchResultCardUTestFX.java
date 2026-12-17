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
package dev.ikm.komet.kview.mvvm.view.search.test;

import dev.ikm.komet.framework.Identicon;
import dev.ikm.komet.kview.mvvm.view.search.NextGenSearchController;
import dev.ikm.komet.kview.mvvm.view.search.SortResultConceptEntryController;
import dev.ikm.komet.kview.mvvm.view.search.SortResultConceptEntryController.DescriptionSemanticRow;
import dev.ikm.komet.kview.mvvm.view.search.SortResultSemanticEntryController;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.coordinate.stamp.calculator.Latest;
import dev.ikm.tinkar.coordinate.stamp.calculator.LatestVersionSearchResult;
import dev.ikm.tinkar.entity.SemanticEntityVersion;
import javafx.css.PseudoClass;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuButton;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import org.carlfx.cognitive.loader.Config;
import org.carlfx.cognitive.loader.FXMLMvvmLoader;
import org.carlfx.cognitive.loader.JFXNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testfx.api.FxRobot;
import org.testfx.api.FxService;
import org.testfx.api.FxToolkit;
import org.testfx.service.support.CaptureSupport;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.CURRENT_JOURNAL_WINDOW_TOPIC;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The result cards of the next-gen search panel, in the panel's own results list, without a data
 * store: the rows are the remote kind, which carry their text and public ids and need no entity.
 */
class SearchResultCardUTestFX {

    private Pane panel;
    private JFXNode<Pane, SortResultConceptEntryController> openCard;
    private JFXNode<Pane, SortResultConceptEntryController> retiredCard;

    @BeforeAll
    static void startToolkit() throws Exception {
        FxToolkit.registerPrimaryStage();
    }

    @BeforeEach
    void showCards() throws Exception {
        FxToolkit.setupStage(stage -> {
            // The first two descriptions fit on one line at any platform's default text size (12px on
            // Windows, 13px on macOS), and the third wraps at any of them.
            openCard = conceptCard("<B>Testahead</B> HCG Urine <B>Test</B> Strip 25 <B>Tests</B>", false,
                    "<B>Testahead</B> HCG Urine <B>Test</B> Strip 25 <B>Tests</B>",
                    "HCG pregnancy <B>test</B> strip, box of 25 <B>tests</B>",
                    "A rapid <B>test</B> for human chorionic gonadotropin in urine, sold as strips in a box of 25 <B>tests</B>");
            JFXNode<Pane, SortResultConceptEntryController> closedCard = conceptCard(
                    "<B>TestPlugCRF</B> CRF-<B>TEST</B>", false, "<B>TestPlugCRF</B> CRF-<B>TEST</B>");
            retiredCard = conceptCard("<B>Testahead</B> URINARY TRACT INFECTION <B>TEST</B> 6 <B>tests</B>", true,
                    "<B>Testahead</B> URINARY TRACT INFECTION <B>TEST</B> 6 <B>tests</B>");

            panel = loadPanel();
            resultsList().setCellFactory(_ -> new ListCell<>() {
                @Override
                protected void updateItem(Node card, boolean empty) {
                    super.updateItem(card, empty);
                    setGraphic(empty ? null : card);
                }
            });
            resultsList().getItems().setAll(closedCard.node(), openCard.node(), retiredCard.node(),
                    semanticEntry("UTI <B>test</B> strips, 12 <B>tests</B>", false),
                    semanticEntry("<B>Testahead</B> Cotinine(COT) Urine <B>Test</B> Dipcard 20 <B>tests</B>", true));
            stage.setScene(new Scene(panel, 372, 640));
            stage.show();
        });
        FxToolkit.setupFixture(() -> {
            wellOf(openCard.node()).setExpanded(true);
            panel.applyCss();
            panel.layout();
        });
    }

    @AfterEach
    void hideCards() throws Exception {
        FxToolkit.cleanupStages();
    }

    @Test
    @DisplayName("The well's header says how many descriptions matched")
    void wellHeaderCountsTheMatches() {
        assertEquals("3 matching descriptions", wellOf(openCard.node()).getText());
        assertEquals("1 matching description", wellOf(retiredCard.node()).getText());
    }

    @Test
    @DisplayName("Only a retired result shows the Retired chip")
    void retiredChipShowsOnlyOnRetiredResults() {
        assertFalse(openCard.node().lookup(".search-retired-label").isVisible());
        assertTrue(retiredCard.node().lookup(".search-retired-label").isVisible());
    }

    @Test
    @DisplayName("An open well lists each matched semantic as a card of its own: a line tall, taller when its text wraps, never wider than the well")
    void openWellListsTheSemantics() {
        Pane well = (Pane) openCard.node().lookup(".descriptions-well");
        List<Node> rows = List.copyOf(well.getChildren());
        assertEquals(3, rows.size());
        for (Node row : rows) {
            assertEquals(well.getWidth() - 10, row.getLayoutBounds().getWidth(), 0.5);
        }
        double oneLine = rows.get(0).getLayoutBounds().getHeight();
        assertEquals(31, oneLine, 1.0);
        assertEquals(oneLine, rows.get(1).getLayoutBounds().getHeight(), 0.5);
        assertTrue(rows.get(2).getLayoutBounds().getHeight() > oneLine + 15, "the long description wraps onto a second line");
        assertTrue(openCard.node().lookupAll(".scroll-bar").isEmpty(), "the well never scrolls");
    }

    @Test
    @DisplayName("A closed well holds no rows")
    void closedWellHoldsNoRows() {
        assertTrue(((Region) retiredCard.node().lookup(".descriptions-well")).getChildrenUnmodifiable().isEmpty());
    }

    @Test
    @DisplayName("A card is as wide as the results list leaves it, so its name wraps and the list never scrolls sideways")
    void cardsFitTheList() {
        double listWidth = resultsList().getWidth();
        for (Node card : List.of(openCard.node(), retiredCard.node())) {
            assertEquals(listWidth - 16, card.getLayoutBounds().getWidth(), 1.0);
        }
    }

    @Test
    @DisplayName("Renders the panel to target/search-panel for a visual check: the cards, the sort menu, the empty list")
    void renderPanel() {
        FxRobot robot = new FxRobot();
        CaptureSupport capture = FxService.serviceContext().getCaptureSupport();
        Path folder = Path.of("target", "search-panel");
        folder.toFile().mkdirs();
        robot.sleep(2000); // the identicons are drawn off the FX thread
        robot.interact(() -> capture.saveImage(robot.capture(panel).getImage(), folder.resolve("cards.png")));

        robot.clickOn(".search-sort-pill");
        robot.interact(() -> {
            ContextMenu menu = robot.listWindows().stream()
                    .filter(ContextMenu.class::isInstance).map(ContextMenu.class::cast).findFirst().orElseThrow();
            capture.saveImage(robot.capture(menu.getScene().getRoot()).getImage(), folder.resolve("menu.png"));
            menu.hide();
        });

        // the controller's set-up, skipped here, is what marks the list as having no results
        robot.interact(() -> {
            resultsList().getItems().clear();
            resultsList().pseudoClassStateChanged(PseudoClass.getPseudoClass("no-results"), true);
        });
        robot.interact(() -> capture.saveImage(robot.capture(panel).getImage(), folder.resolve("empty.png")));
        assertTrue(folder.resolve("cards.png").toFile().exists());
    }

    /**
     * The panel as next-gen-search.fxml lays it out. Its controller's own set-up needs a journal's
     * view and a data store, so it is skipped, and the pieces it would fill are filled here.
     */
    private static Pane loadPanel() {
        FXMLLoader loader = new FXMLLoader(NextGenSearchController.class.getResource("next-gen-search.fxml"));
        loader.setControllerFactory(_ -> new NextGenSearchController() {
            @Override
            public void initialize() {
            }
        });
        Pane panel;
        try {
            panel = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ((TextField) panel.lookup(".search-text-field")).setText("test");
        ((Label) panel.lookup(".search-result-count")).setText("128 results");

        MenuButton pill = (MenuButton) panel.lookup(".search-sort-pill");
        pill.setText("Top component");
        ToggleGroup group = new ToggleGroup();
        for (String sort : List.of("Top component", "Top component (alphabetical)", "Matched description",
                "Matched description (alphabetical)")) {
            RadioMenuItem item = new RadioMenuItem(sort);
            item.setToggleGroup(group);
            item.setSelected(sort.equals("Top component"));
            pill.getItems().add(item);
        }

        Label placeholder = new Label("No results for \u201Ctest\u201D.");
        placeholder.getStyleClass().add("search-placeholder");
        @SuppressWarnings("unchecked")
        ListView<Node> results = (ListView<Node>) panel.lookup(".outer-list-view");
        results.setPlaceholder(placeholder);
        return panel;
    }

    @SuppressWarnings("unchecked")
    private ListView<Node> resultsList() {
        return (ListView<Node>) panel.lookup(".outer-list-view");
    }

    private static TitledPane wellOf(Node card) {
        return (TitledPane) card.lookup(".search-entry-title-pane");
    }

    /** A concept result card, loaded as the results list's cell loads it. */
    private static JFXNode<Pane, SortResultConceptEntryController> conceptCard(String name, boolean retired,
                                                                             String... matches) {
        Config config = new Config(SortResultConceptEntryController.class.getResource("search-result-concept-entry.fxml"));
        config.updateViewModel("searchEntryViewModel", viewModel ->
                viewModel.addProperty(CURRENT_JOURNAL_WINDOW_TOPIC, UUID.randomUUID()));
        JFXNode<Pane, SortResultConceptEntryController> card = FXMLMvvmLoader.make(config);
        SortResultConceptEntryController controller = card.controller();
        controller.setIdenticon(Identicon.generateIdenticonImage(PublicIds.of(uuid(name))));
        controller.setComponentText(name);
        controller.setRetired(retired);
        for (String match : matches) {
            controller.getMatchedDescriptions().add(new DescriptionSemanticRow(
                    new LatestVersionSearchResult(new Latest<>(SemanticEntityVersion.class), 0, 1, match),
                    List.of(uuid("semantic " + match))));
        }
        return card;
    }

    /** A single-semantic result, as the list shows them when sorted by matched description. */
    private static Node semanticEntry(String text, boolean retired) {
        Config config = new Config(SortResultSemanticEntryController.class.getResource("search-result-semantic-entry.fxml"));
        config.updateViewModel("searchEntryViewModel", viewModel ->
                viewModel.addProperty(CURRENT_JOURNAL_WINDOW_TOPIC, UUID.randomUUID()));
        JFXNode<Pane, SortResultSemanticEntryController> entry = FXMLMvvmLoader.make(config);
        entry.controller().setIdenticon(Identicon.generateIdenticonImage(PublicIds.of(uuid(text))));
        entry.controller().setSemanticText(text);
        entry.controller().setRetired(retired);
        return entry.node();
    }

    private static UUID uuid(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }
}
