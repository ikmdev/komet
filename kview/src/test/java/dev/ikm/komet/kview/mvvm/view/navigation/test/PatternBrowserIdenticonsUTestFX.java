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
package dev.ikm.komet.kview.mvvm.view.navigation.test;

import dev.ikm.komet.framework.view.ObservableViewNoOverride;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.common.ViewCalculatorUtils;
import dev.ikm.komet.kview.mvvm.view.navigation.PatternSemanticListCell;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.coordinate.Coordinates;
import dev.ikm.tinkar.entity.EntityService;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testfx.api.FxRobot;
import org.testfx.api.FxToolkit;
import org.testfx.util.WaitForAsyncUtils;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The identicons of the semantics listed in the pattern browser's cards: muted at rest, and in full
 * colour on the hovered and the selected row, as in the concept navigator. Two patterns of the
 * starter set are listed, each in a list of its own as in the browser.
 *
 * <p>The card itself (pattern-nav-entry.fxml) is not built here: it reads the user's settings, and
 * the preferences service is not found on the test class path.
 */
class PatternBrowserIdenticonsUTestFX {

    private static final File STARTER_DATA = new File("target/data/ike-starter-set-reasoned-pb.zip");
    private static final int ROWS = 3;

    private final FxRobot robot = new FxRobot();

    private ListView<Object> onePattern;
    private ListView<Object> anotherPattern;
    /** Where the pointer rests off every row. */
    private Region elsewhere;

    @BeforeAll
    static void startStoreAndToolkit() throws Exception {
        assertTrue(STARTER_DATA.exists(), "Starter data must be at " + STARTER_DATA.getAbsolutePath());
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("pattern-browser-identicons-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        assertTrue(new LoadEntitiesFromProtobufFile(STARTER_DATA).compute().getTotalCount() > 0);
        FxToolkit.registerPrimaryStage();
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    @BeforeEach
    void showLists() throws Exception {
        List<Long> patterns = new ArrayList<>();
        EntityService.get().forEachPatternEntity(pattern -> {
            synchronized (patterns) {
                patterns.add(pattern.nid());
            }
        });
        List<Long> listed = patterns.stream()
                .filter(nid -> EntityService.get().countSemanticsOfPattern(nid) >= ROWS)
                .sorted().limit(2).toList();
        FxToolkit.setupStage(stage -> {
            ViewProperties view = new ObservableViewNoOverride(Coordinates.View.DefaultView(), "journal view")
                    .makeOverridableViewProperties("journal");
            onePattern = semanticsOf(listed.get(0), view);
            anotherPattern = semanticsOf(listed.get(1), view);
            elsewhere = new Region();
            elsewhere.setMinHeight(40);
            stage.setScene(new Scene(new VBox(elsewhere, onePattern, anotherPattern), 430, 400));
            stage.show();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @AfterEach
    void hideLists() throws Exception {
        FxToolkit.cleanupStages();
    }

    /** A card's list of semantics, set up as PatternNavEntryController sets it up. */
    private static ListView<Object> semanticsOf(long patternNid, ViewProperties view) {
        ListView<Object> list = new ListView<>();
        list.setFixedCellSize(40);
        list.setCellFactory(_ -> new PatternSemanticListCell(
                ViewCalculatorUtils.getFetchSemanticDescriptionFunction(view), view));
        EntityService.get().semanticsOfPattern(patternNid, 0, ROWS)
                .forEach(semantic -> list.getItems().add(semantic.nid()));
        return list;
    }

    private static <T> T onFx(Callable<T> read) throws Exception {
        return FxToolkit.setupFixture(read);
    }

    /** The rows of a list, top down. */
    private static List<ListCell<?>> rows(ListView<Object> list) throws Exception {
        return onFx(() -> {
            List<ListCell<?>> rows = new ArrayList<>();
            list.lookupAll(".list-cell").forEach(node -> {
                if (node instanceof ListCell<?> cell && !cell.isEmpty()) {
                    rows.add(cell);
                }
            });
            rows.sort(Comparator.comparingInt(ListCell::getIndex));
            return rows;
        });
    }

    /** Which of a list's rows have a muted identicon: faded and desaturated. */
    private static List<Boolean> muted(ListView<Object> list) throws Exception {
        List<Boolean> muted = new ArrayList<>();
        for (ListCell<?> row : rows(list)) {
            Node identicon = onFx(() -> ((Label) row.lookup(".pattern-instance")).getGraphic());
            muted.add(onFx(() -> identicon.getOpacity() < 1 && identicon.getEffect() != null));
        }
        return muted;
    }

    @Test
    @DisplayName("A semantic's identicon is in full colour while its row is hovered or is the one selected in the browser")
    void identiconsComeToLifeOnTheHoveredAndTheSelectedRow() throws Exception {
        robot.moveTo(elsewhere);
        assertEquals(List.of(true, true, true), muted(onePattern), "at rest");

        robot.moveTo(rows(onePattern).get(1));
        assertEquals(List.of(true, false, true), muted(onePattern), "the second row is hovered");

        robot.clickOn(rows(onePattern).get(0)).moveTo(elsewhere);
        assertEquals(List.of(false, true, true), muted(onePattern), "the first row is selected");

        robot.clickOn(rows(anotherPattern).get(2)).moveTo(elsewhere);
        assertEquals(List.of(true, true, false), muted(anotherPattern), "a row of the other pattern is selected");
        assertEquals(List.of(true, true, true), muted(onePattern), "and no longer one here");
    }
}
