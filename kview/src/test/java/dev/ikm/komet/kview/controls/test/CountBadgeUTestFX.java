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
import dev.ikm.komet.layout.KlSidebarIcons;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxToolkit;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The count on a sidebar toggle is drawn in full, on the corner of its icon, at every text size. The
 * toggle is built as the journal's sidebar builds it ({@code journal.fxml}): a graphic fixed at the
 * 20px width of its icon, with the count on the icon's top-right corner, under {@code kview.css}. A
 * plain label in the count's place is the fault the control is for: given the graphic's width, it
 * draws an ellipsis in place of a count it has no room for. The badge's height and place are the
 * stylesheet's: at a fixed height the digits of a larger text size were cut off at the bottom, and
 * placed from the top of the graphic, which grows with the toggle, the badge left the icon.
 */
@ExtendWith(ApplicationExtension.class)
class CountBadgeUTestFX {

    private static final double GRAPHIC_WIDTH = 20;

    /**
     * The most a badge may be shorter than its line of text, in px: a line is taller than its digits,
     * and both heights are whole pixels, so one pixel short still shows the digits whole. At a fixed
     * 14px the badge was five short at the largest text size, and its digits were cut off.
     */
    private static final double MOST_SHORTER_THAN_TEXT = 1;

    /** How far above the top of the icon the middle of the badge is, in px, at every text size. */
    private static final double ABOVE_ICON = 5;

    private Stage stage;
    private CountBadge badge;
    private StackPane badgeGraphic;
    private Label plain;

    @BeforeEach
    void showSidebar() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            this.stage = stage;
            badge = new CountBadge();
            plain = new Label();
            plain.getStyleClass().add("change-count-badge");
            badgeGraphic = graphic(badge);
            VBox sidebar = new VBox(toggle(badgeGraphic), toggle(graphic(plain)));
            sidebar.getStyleClass().addAll("side-bar", "journal-side-bar");
            Scene scene = new Scene(new StackPane(sidebar), 300, 300);
            scene.getStylesheets().add(CountBadge.class.getResource("/dev/ikm/komet/kview/mvvm/view/kview.css").toExternalForm());
            stage.setScene(scene);
            stage.show();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @AfterEach
    void closeStage() throws Exception {
        FxToolkit.setupFixture(() -> stage.close());
    }

    /** A toggle's graphic as journal.fxml has it: the icon, and the count on its top-right corner. */
    private static StackPane graphic(Label count) {
        SVGPath pencil = new SVGPath();
        pencil.setContent(KlSidebarIcons.PENCIL);
        Region icon = new Region();
        icon.getStyleClass().add("icon");
        icon.setShape(pencil);
        StackPane graphic = new StackPane(icon, count);
        graphic.getStyleClass().add("unpublished-changes-graphic");
        return graphic;
    }

    private static ToggleButton toggle(StackPane graphic) {
        ToggleButton toggle = new ToggleButton("ToggleButton");
        toggle.setGraphic(graphic);
        return toggle;
    }

    /** Lays the sidebar out at a text size and reads the text a label draws, which is its own text or what is left of it. */
    private String drawn(Label label, TextSize size) throws Exception {
        return FxToolkit.setupFixture(() -> {
            stage.getScene().getStylesheets().removeIf(url -> url.startsWith("data:"));
            stage.getScene().getStylesheets().add(TextSizeStylesheet.stylesheetUrlFor(size));
            stage.getScene().getRoot().applyCss();
            stage.getScene().getRoot().layout();
            return ((Text) label.lookup(".text")).getText();
        });
    }

    private String drawnFor(int count, TextSize size) throws Exception {
        FxToolkit.setupFixture(() -> badge.setCount(count));
        return drawn(badge, size);
    }

    /** How much shorter the badge is than its line of text, in px, at a text size. */
    private double shorterThanItsText(TextSize size) throws Exception {
        drawnFor(24, size);
        return FxToolkit.setupFixture(() ->
                ((Text) badge.lookup(".text")).getLayoutBounds().getHeight() - badge.getHeight());
    }

    /** How far the middle of the badge is above the top of its icon, in px, at a text size. */
    private double aboveIcon(TextSize size) throws Exception {
        drawnFor(24, size);
        return FxToolkit.setupFixture(() -> {
            Region icon = (Region) badgeGraphic.getChildren().getFirst();
            // The top of the icon's box: the pencil is drawn inside it, a little below.
            double iconTop = icon.localToScene(icon.getLayoutBounds()).getMinY();
            return iconTop - badge.localToScene(badge.getBoundsInLocal()).getCenterY();
        });
    }

    @Test
    @DisplayName("A count of one, two or three characters is drawn in full at every text size")
    void aCountIsDrawnInFull() throws Exception {
        for (TextSize size : TextSize.values()) {
            assertEquals("7", drawnFor(7, size), "at " + size);
            assertEquals("24", drawnFor(24, size), "at " + size);
            assertEquals("99", drawnFor(99, size), "at " + size);
            assertEquals("99+", drawnFor(100, size), "at " + size);
        }
    }

    @Test
    @DisplayName("The badge is tall enough for its text at every text size")
    void theBadgeIsTallEnoughForItsText() throws Exception {
        for (TextSize size : TextSize.values()) {
            double shorter = shorterThanItsText(size);
            assertTrue(shorter <= MOST_SHORTER_THAN_TEXT,
                    "the badge is " + shorter + "px shorter than its line of text at " + size);
        }
    }

    @Test
    @DisplayName("The badge is on the corner of its icon at every text size")
    void theBadgeStaysOnItsIcon() throws Exception {
        for (TextSize size : TextSize.values()) {
            assertEquals(ABOVE_ICON, aboveIcon(size), 0.75, "the badge's middle above the icon's top, at " + size);
        }
    }

    @Test
    @DisplayName("A count above 99 reads 99+")
    void aCountAboveTheMostShownReadsAsThatAndMore() {
        assertEquals("99", CountBadge.text(99));
        assertEquals("99+", CountBadge.text(100));
        assertEquals("99+", CountBadge.text(4096));
    }

    @Test
    @DisplayName("A plain label in the count's place draws an ellipsis for a count it has no room for")
    void aPlainLabelInItsPlaceIsClipped() throws Exception {
        FxToolkit.setupFixture(() -> plain.setText("128"));
        assertNotEquals("128", drawn(plain, TextSize.EXTRA_LARGE),
                "the test would not see the fault: a plain label has room for three digits here");
    }

    @Test
    @DisplayName("The count does not widen the toggle's graphic, so the icon stays where it is")
    void theGraphicStaysTheWidthOfItsIcon() throws Exception {
        drawnFor(100, TextSize.EXTRA_LARGE);
        double width = FxToolkit.setupFixture(() -> badgeGraphic.getWidth());
        double badgeWidth = FxToolkit.setupFixture(() -> badge.getWidth());
        assertEquals(GRAPHIC_WIDTH, width, 0.01);
        assertTrue(badgeWidth > GRAPHIC_WIDTH, "the count is wider than the graphic it is in: " + badgeWidth);
    }

    @Test
    @DisplayName("The badge is shown while its count is above zero")
    void theBadgeIsShownAboveZero() throws Exception {
        assertFalse(FxToolkit.setupFixture(() -> badge.isVisible()), "a count of zero");
        FxToolkit.setupFixture(() -> badge.setCount(1));
        assertTrue(FxToolkit.setupFixture(() -> badge.isVisible()), "a count of one");
        FxToolkit.setupFixture(() -> badge.setCount(0));
        assertFalse(FxToolkit.setupFixture(() -> badge.isVisible()), "back at zero");
    }
}
