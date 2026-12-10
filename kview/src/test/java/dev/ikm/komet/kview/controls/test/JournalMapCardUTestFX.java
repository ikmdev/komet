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

import dev.ikm.komet.kview.mvvm.view.journal.JournalMapCard;
import dev.ikm.komet.kview.mvvm.view.journal.JournalWindowItem;
import dev.ikm.komet.kview.mvvm.view.journal.JournalWindowItem.Glyph;
import javafx.geometry.BoundingBox;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.MouseButton;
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
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The journal's map as a card over the journal's bottom-right corner ({@link JournalMapCard}): quiet until
 * the pointer reaches for it, no larger than its map, and with a button at its corner that asks for the
 * map to be taken off the journal.
 */
@ExtendWith(ApplicationExtension.class)
class JournalMapCardUTestFX {

    private static final double TOLERANCE = 1;
    private static final double MARGIN = 20;
    private static final double JOURNAL_WIDTH = 5184;
    private static final double JOURNAL_HEIGHT = 3240;
    /** Longer than the card takes to come forward or fall back. */
    private static final long WAKE_MILLIS = 400;

    private final JournalWindowItem asthma = JournalWindowItem.builder(UUID.randomUUID()).title("Asthma")
            .kind("Concept").glyph(Glyph.CONCEPT).bounds(new BoundingBox(2000, 300, 672, 1032)).build();

    private JournalMapCard card;
    private Region journal;
    private StackPane root;
    private int dismissed;
    private int journalPresses;
    private final List<JournalWindowItem> wentTo = new ArrayList<>();
    private final List<Point2D> pannedTo = new ArrayList<>();

    @BeforeEach
    void showCard() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            card = new JournalMapCard();
            card.setOnDismiss(() -> dismissed++);
            card.getMap().setOnGoTo(wentTo::add);
            card.getMap().setOnPanTo(pannedTo::add);
            card.getMap().setJournalWidth(JOURNAL_WIDTH);
            card.getMap().setJournalHeight(JOURNAL_HEIGHT);
            card.getMap().setVisibleJournalBounds(new BoundingBox(0, 0, 1500, 900));
            card.getMap().getItems().setAll(asthma);

            journal = new Region();
            journal.setStyle("-fx-background-color: #E6EBF3;");
            journal.setOnMousePressed(mouseEvent -> journalPresses++);
            StackPane.setAlignment(card, Pos.BOTTOM_RIGHT);
            StackPane.setMargin(card, new Insets(0, MARGIN, MARGIN, 0));
            root = new StackPane(journal, card);
            Scene scene = new Scene(root, 700, 500);
            scene.getStylesheets().add(JournalMapCard.class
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
    void theCardIsNoLargerThanItsMapAndLeavesTheJournalToTheJournal(FxRobot robot) {
        Region map = card.getMap();
        Region mapJournal = (Region) map.lookup(".map-journal");
        assertEquals(228, card.getWidth(), TOLERANCE);
        assertEquals(mapJournal.getWidth() * JOURNAL_HEIGHT / JOURNAL_WIDTH, mapJournal.getHeight(), TOLERANCE,
                "the journal keeps its proportions");
        assertEquals(map.getHeight() + 12, card.getHeight(), TOLERANCE);
        assertEquals(root.getWidth() - MARGIN, card.getLayoutX() + card.getWidth(), TOLERANCE);
        assertEquals(root.getHeight() - MARGIN, card.getLayoutY() + card.getHeight(), TOLERANCE);

        // A press beside the card is the journal's.
        robot.clickOn(root.localToScreen(100, 100), MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(1, journalPresses);
        assertEquals(0, dismissed);
    }

    @Test
    void theCardIsQuietUntilItIsReachedFor(FxRobot robot) {
        Node close = card.lookup("#journalMapCardClose");
        robot.moveTo(root.localToScreen(100, 100));
        settle();
        assertEquals(0.6, card.getOpacity(), 0.01, "faded at rest");
        assertEquals(0, close.getOpacity(), 0.01, "no button at rest");
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "journal-map-card-rest.png"));

        // The part of the button that stands outside the card is the journal's while it is not seen.
        Point2D outsideCorner = close.localToScreen(18, 4);
        assertFalse(card.getLayoutBounds().contains(card.screenToLocal(outsideCorner)));
        robot.clickOn(outsideCorner, MouseButton.PRIMARY);
        settle();
        assertEquals(0, dismissed);
        assertEquals(1, journalPresses);
        assertEquals(0.6, card.getOpacity(), 0.01);

        robot.moveTo(card.getMap());
        settle();
        assertEquals(1, card.getOpacity(), 0.01, "in full under the pointer");
        assertEquals(1, close.getOpacity(), 0.01);
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(),
                Path.of("target", "journal-map-card-awake.png"));

        robot.moveTo(root.localToScreen(100, 100));
        settle();
        assertEquals(0.6, card.getOpacity(), 0.01, "and quiet again once left");
        assertEquals(0, close.getOpacity(), 0.01);
    }

    @Test
    void theMapOnTheCardGoesToWindowsAndPansAndItsButtonDismisses(FxRobot robot) {
        Node block = card.lookupAll(".map-block").stream()
                .filter(node -> "Asthma".equals(node.getAccessibleText())).findFirst().orElseThrow();
        robot.clickOn(block, MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(List.of(asthma), wentTo);
        assertEquals(List.of(), pannedTo);

        Region mapJournal = (Region) card.getMap().lookup(".map-journal");
        double scale = mapJournal.getWidth() / JOURNAL_WIDTH;
        robot.clickOn(mapJournal.localToScreen(3000 * scale, 2400 * scale), MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(1, pannedTo.size());
        assertEquals(3000 - 750, pannedTo.getLast().getX(), 1 / scale);
        assertEquals(2400 - 450, pannedTo.getLast().getY(), 1 / scale);
        assertEquals(0, dismissed);

        settle();
        robot.clickOn("#journalMapCardClose", MouseButton.PRIMARY);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(1, dismissed);
        assertEquals(0, journalPresses, "nothing of this reached the journal under the card");
        assertTrue(card.isVisible(), "the card only asks: what holds it takes it off the journal");
    }

    /** Waits for the card to finish coming forward or falling back. */
    private static void settle() {
        WaitForAsyncUtils.sleep(WAKE_MILLIS, TimeUnit.MILLISECONDS);
        WaitForAsyncUtils.waitForFxEvents();
    }
}
