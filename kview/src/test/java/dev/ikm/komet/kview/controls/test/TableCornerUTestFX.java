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

import javafx.css.CssParser;
import javafx.scene.Scene;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxToolkit;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * The corner at the right end of a table's heading row, where the button for its columns is, under
 * {@code kview.css}. In a general-purpose window it has the color of the headings. That color is
 * defined for the tables of those windows only. The rule for the corner was once written for every
 * table, and a table anywhere else, such as the list of a plugin's window, made JavaFX log a warning
 * each time it read the rule: a name it could not read as a color.
 */
@ExtendWith(ApplicationExtension.class)
class TableCornerUTestFX {

    private Stage stage;
    private TableView<String> elsewhere;
    private TableView<String> inWindow;

    @BeforeEach
    void showTables() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            this.stage = stage;
            // JavaFX keeps what it could not read of a stylesheet from when this list is first asked for.
            CssParser.errorsProperty().clear();
            elsewhere = table();
            inWindow = table();
            VBox window = new VBox(inWindow);
            window.getStyleClass().add("gen-purpose-window");
            Scene scene = new Scene(new HBox(elsewhere, window), 600, 300);
            scene.getStylesheets().add(TableCornerUTestFX.class
                    .getResource("/dev/ikm/komet/kview/mvvm/view/kview.css").toExternalForm());
            stage.setScene(scene);
            stage.show();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @AfterEach
    void closeStage() throws Exception {
        FxToolkit.setupFixture(() -> stage.close());
    }

    private static TableView<String> table() {
        TableView<String> table = new TableView<>();
        table.getColumns().add(new TableColumn<>("Name"));
        table.setTableMenuButtonVisible(true);
        return table;
    }

    private static Region corner(TableView<String> table) {
        table.applyCss();
        table.layout();
        return (Region) table.lookup(".show-hide-columns-button");
    }

    @Test
    void aTableOutsideAGeneralPurposeWindowIsStyledWithoutAWarning() throws Exception {
        List<String> warnings = FxToolkit.setupFixture(() -> {
            assertNotNull(corner(elsewhere));
            return CssParser.errorsProperty().stream().map(CssParser.ParseError::getMessage)
                    .filter(message -> message.contains("show-hide-columns-button")).toList();
        });
        assertEquals(List.of(), warnings);
    }

    @Test
    void theCornerOfATableInAGeneralPurposeWindowHasTheColorOfItsHeadings() throws Exception {
        Region corner = FxToolkit.setupFixture(() -> corner(inWindow));
        assertEquals(Color.web("#DCE3F1"), corner.getBackground().getFills().getFirst().getFill());
        Region heading = FxToolkit.setupFixture(() -> (Region) inWindow.lookup(".column-header"));
        assertEquals(heading.getBackground().getFills().getFirst().getFill(),
                corner.getBackground().getFills().getFirst().getFill());
    }
}
