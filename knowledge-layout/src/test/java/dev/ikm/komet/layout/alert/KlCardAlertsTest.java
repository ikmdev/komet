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
package dev.ikm.komet.layout.alert;

import dev.ikm.komet.layout.HeadlessFx;
import dev.ikm.komet.layout.controls.KlExpansionOverlay;
import dev.ikm.komet.layout_engine.window.DraggableSupport;
import dev.ikm.komet.layout_engine.window.WindowSupport;
import dev.ikm.tinkar.common.alert.AlertObject;
import dev.ikm.tinkar.common.alert.AlertStreams;
import dev.ikm.tinkar.common.util.broadcast.Subscriber;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.robot.Robot;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Alerts over three windows in one scene, as on a journal: that each blocks its own window only, in any
 * order of answers, and that the keys go to the window the person is working in. Presses and keys come
 * from the toolkit's robot, so they take the same way as a person's.
 */
class KlCardAlertsTest {

    /** A window of a journal: a bar with a close button, and a text area and a button in it. */
    private static final class Window extends BorderPane {
        final Button closeButton = new Button("Close");
        final TextArea text = new TextArea();
        final Button work = new Button("Work");
        final HBox bar = new HBox(8, new Label("Title"), closeButton);
        final List<String> done = new ArrayList<>();

        Window(String name, double x, double y, double width, double height) {
            setTop(bar);
            setCenter(text);
            setBottom(work);
            work.setOnAction(event -> done.add("worked"));
            resizeRelocate(x, y, width, height);
            setPrefSize(width, height);
            setStyle("-fx-background-color: white;");
            KlCardAlerts.on(this).named(() -> name).below(bar);
        }

        KlCardAlerts alerts() {
            return KlCardAlerts.on(this);
        }

        KlCardAlert.Builder question(String heading) {
            return question(heading, StillFits.ALWAYS);
        }

        KlCardAlert.Builder question(String heading, StillFits stillFits) {
            return KlCardAlert.question(heading, stillFits).choice("Save", () -> done.add("saved " + heading))
                    .cancel("Cancel", () -> done.add("cancelled " + heading));
        }
    }

    /** For one step on the JavaFX thread: only so that a test that hangs ends. A slow machine needs seconds. */
    private static final long AT_MOST_SECONDS = 30;

    private Stage stage;
    private Robot robot;
    private Pane journal;
    private Window a;
    private Window b;
    private Window c;
    private final List<AlertObject> recorded = new CopyOnWriteArrayList<>();
    private final Subscriber<AlertObject> recorder = recorded::add;

    @BeforeAll
    static void startFx() {
        HeadlessFx.select();
        CompletableFuture<Void> started = new CompletableFuture<>();
        Platform.startup(() -> started.complete(null));
        started.orTimeout(20, TimeUnit.SECONDS).join();
        Platform.setImplicitExit(false);                            // each test closes the only stage
    }

    @BeforeEach
    void openWindows() {
        AlertStreams.getRoot().addSubscriberWithWeakReference(recorder);
        onFx(() -> {
            a = new Window("Document A", 20, 20, 480, 500);
            b = new Window("Document B", 520, 20, 480, 500);
            c = new Window("Document C", 20, 540, 480, 200);
            journal = new Pane(a, b, c);
            stage = new Stage();
            stage.setScene(new Scene(journal, 1060, 760));
            stage.show();
            journal.requestFocus();                                 // in none of the windows
            robot = new Robot();
        });
        settle();
    }

    @AfterEach
    void closeWindows() {
        AlertStreams.getRoot().removeSubscriber(recorder);
        onFx(stage::close);
    }

    @Test
    void twoWindowsAskAtOnceAndAreAnsweredInTheOrderTheyAsked() {
        askBothAndAnswer(true);
    }

    @Test
    void twoWindowsAskAtOnceAndAreAnsweredInTheOtherOrder() {
        askBothAndAnswer(false);
    }

    private void askBothAndAnswer(boolean firstAskedFirst) {
        onFx(() -> {
            a.alerts().show(a.question("A?").build());
            b.alerts().show(b.question("B?").build());
        });
        settle();
        assertTrue(read(() -> a.alerts().isAsking() && b.alerts().isAsking()));

        clickOn(c.work);                                            // the third goes on with its work
        assertEquals(List.of("worked"), c.done);

        Window first = firstAskedFirst ? a : b;
        Window second = firstAskedFirst ? b : a;
        clickOn(button(first, "Choice1"));
        assertEquals(1, first.done.size());
        assertFalse(read(first.alerts()::isAsking));
        assertTrue(read(second.alerts()::isAsking), "the other question stays open");
        clickOn(first.work);                                        // answered, the window works again
        assertEquals("worked", first.done.getLast());

        clickOn(button(second, "Choice1"));
        assertEquals(List.of(second == a ? "saved A?" : "saved B?"), second.done);
        clickOn(second.work);
        assertEquals("worked", second.done.getLast());
    }

    @Test
    void aQuestionBlocksWhatItCoversAndNotTheBarOrTheEdges() {
        onFx(() -> a.alerts().show(a.question("A?").build()));
        settle();

        clickOn(a.work);
        assertEquals(List.of(), a.done, "the button under the question takes no press");

        onFx(() -> a.closeButton.setOnAction(event -> a.done.add("close")));
        clickOn(a.closeButton);
        assertEquals(List.of("close"), a.done, "the window can be closed while it asks");
    }

    @Test
    void aWindowIsMovedAndResizedWhileItAsks() {
        WindowSupport support = read(() -> WindowSupport.setupWindowSupport(a));
        onFx(() -> {
            DraggableSupport.addDraggableNodes(a, a.bar);
            a.setPrefSize(470, 490);                                // its handles are placed as its size changes
            a.alerts().show(a.question("A?").build());
        });
        settle();
        drag(300, 34, 340, 64);                                     // by the bar
        assertEquals(new Point2D(60, 50), read(() -> a.localToParent(0, 0)));
        drag(60 + 470 - 2, 300, 60 + 470 + 98, 300);                // by the inner half of the right edge
        assertEquals(570, read(a::getWidth), 1);
        drag(300, 50 + 490 - 2, 300, 50 + 490 + 38);                // and of the bottom edge
        assertEquals(530, read(a::getHeight), 1);
        assertTrue(read(a.alerts()::isAsking));
        assertEquals(List.of(), a.done);
        onFx(support::removeSupport);
    }

    @Test
    void aQuestionDoesNotTakeTheKeysFromAPersonTypingInAnotherWindow() {
        clickOn(b.text);
        type(KeyCode.H, KeyCode.I);
        onFx(() -> a.alerts().show(a.question("A?").build()));
        settle();
        type(KeyCode.ENTER, KeyCode.H, KeyCode.O, KeyCode.ESCAPE);

        assertEquals("hi\nho", read(b.text::getText));
        assertEquals(List.of(), a.done, "Return and Escape were for the text");
        assertTrue(read(a.alerts()::isAsking));
    }

    @Test
    void aQuestionTakesTheKeysOfItsOwnWindowAndGivesThemBack() {
        clickOn(a.text);
        onFx(() -> a.alerts().show(a.question("A?").build()));
        settle();
        type(KeyCode.X);
        assertEquals("", read(a.text::getText), "what is covered gets no key");

        waitUntilKeysAnswer();
        type(KeyCode.ENTER);
        assertEquals(List.of("saved A?"), a.done);
        type(KeyCode.Y);
        assertEquals("y", read(a.text::getText), "the person goes on where they were");
    }

    @Test
    void aKeyThatWasOnItsWayToTheTextDoesNotAnswer() {
        clickOn(a.text);
        onFx(() -> {                                                // in one turn: the pause is short, and a machine can be slow
            a.alerts().show(a.question("A?").build());
            List.of(KeyCode.ENTER, KeyCode.SPACE, KeyCode.ESCAPE).forEach(this::press);
            assertTrue(KlCardAlerts.isInQuestion(a.getScene().getFocusOwner()), "the question had the keys");
        });
        settle();
        assertEquals(List.of(), a.done);
        assertTrue(read(a.alerts()::isAsking));
        assertEquals("", read(a.text::getText));
    }

    @Test
    void returnAndEscapeAnswerOnlyTheWindowInUse() {
        onFx(() -> {
            a.alerts().show(a.question("A?").build());
            b.alerts().show(b.question("B?").build());
        });
        settle();
        clickOn(panel(b));
        type(KeyCode.ESCAPE);
        assertEquals(List.of("cancelled B?"), b.done);
        assertEquals(List.of(), a.done);

        clickOn(panel(a));
        type(KeyCode.ENTER);
        assertEquals(List.of("saved A?"), a.done);
        assertEquals(List.of("cancelled B?"), b.done);
    }

    @Test
    void returnDoesNotGiveAnAnswerThatLosesSomething() {
        onFx(() -> a.alerts().show(KlCardAlert.question("Discard 3 edits?", StillFits.ALWAYS)
                .destructiveChoice("Discard", () -> a.done.add("discarded"))
                .cancel("Keep Edits", () -> a.done.add("kept")).build()));
        settle();
        clickOn(panel(a));
        type(KeyCode.ENTER);
        assertEquals(List.of("kept"), a.done);
    }

    @Test
    void aFieldHasTheKeysAndReturnWaitsUntilItIsFilled() {
        TextField title = read(() -> new TextField("Copy"));
        onFx(() -> a.alerts().show(KlCardAlert.question("Save a copy?", StillFits.ALWAYS)
                .field("Title", title)
                .choice("Save", KlCardAlert.filled(title), () -> a.done.add("saved " + title.getText())).build()));
        settle();
        clickOn(panel(a));
        type(KeyCode.BACK_SPACE);                                   // the proposed title is selected
        assertEquals("", read(title::getText));
        type(KeyCode.ENTER);
        assertEquals(List.of(), a.done);
        type(KeyCode.N, KeyCode.ENTER);
        assertEquals(List.of("saved n"), a.done);
    }

    @Test
    void aFieldHasTheKeysAtOnceInTheWindowInUse() {
        TextArea message = read(() -> new TextArea());
        onFx(a.work::requestFocus);
        onFx(() -> {
            a.alerts().show(KlCardAlert.question("Commit?", StillFits.ALWAYS).field("What did you change?", message).build());
            assertSame(message, a.getScene().getFocusOwner(), "typing goes on in the question, with no press first");
        });
        settle();
        onFx(() -> {                                                // as fast as keys can come, well within the pause
            panel(a).takeFocus(false);
            for (String character : List.of("a", " ", "b", "\r")) {
                Event.fireEvent(message, new KeyEvent(KeyEvent.KEY_TYPED, character, "", KeyCode.UNDEFINED, false, false, false, false));
            }
        });
        assertEquals("a b", read(message::getText), "a space is a part of the text; Return is held back");
    }

    @Test
    void aPressOnTheWordsLeavesTheKeysInTheFieldUnlessItSelectsWords() {
        TextField title = read(() -> new TextField("Copy"));
        onFx(b.work::requestFocus);
        onFx(() -> a.alerts().show(KlCardAlert.question("Save a copy?", StillFits.ALWAYS)
                .field("Title", title).build()));
        settle();
        AlertText heading = read(() -> (AlertText) panel(a).lookup(".card-alert-heading"));
        clickOn(heading);                                           // the person turns to this window
        type(KeyCode.N, KeyCode.E);
        assertEquals("ne", read(title::getText));
        waitOutDoubleClick();
        clickOn(heading);
        type(KeyCode.W);
        assertEquals("new", read(title::getText), "typing goes on where it was");
        waitOutDoubleClick();
        Bounds words = read(() -> heading.localToScene(heading.getLayoutBounds()));
        doubleClickAt(words.getCenterX(), words.getCenterY());
        assertTrue(read(heading::hasSelection));
        assertSame(heading, read(() -> a.getScene().getFocusOwner()), "the word can be copied");
    }

    @Test
    void aPressOnTheBarOfAWindowThatAsksMakesItTheOneInUse() {
        onFx(b.work::requestFocus);
        onFx(() -> a.alerts().show(a.question("A?").build()));
        settle();
        drag(300, 34, 320, 44);                                     // moved by its bar
        settle();
        assertTrue(read(() -> KlCardAlerts.isInQuestion(a.getScene().getFocusOwner())));
        type(KeyCode.ENTER);
        assertFalse(read(a.alerts()::isAsking));
    }

    @Test
    void theFocusIsSentOnFromWhatAQuestionCovers() {
        onFx(() -> a.alerts().show(a.question("A?").build()));
        settle();
        onFx(a.work::requestFocus);                                 // as Tab from the window before does
        settle();
        assertSame(read(() -> panel(a)), read(() -> stage.getScene().getFocusOwner()));
        onFx(b.text::requestFocus);
        settle();
        assertSame(b.text, read(() -> stage.getScene().getFocusOwner()), "another window keeps it");
    }

    @Test
    void closingAWindowIsCancelForEverythingItAsks() {
        onFx(() -> {
            a.alerts().show(a.question("One?").build());
            a.alerts().show(a.question("Two?").build());
            b.alerts().show(b.question("B?").build());
            a.alerts().close();
            a.alerts().show(a.question("Too late?").build());
        });
        assertEquals(List.of("cancelled One?", "cancelled Two?", "cancelled Too late?"), a.done);
        assertTrue(read(b.alerts()::isAsking));
        assertNull(read(a.alerts()::getQuestion));
    }

    @Test
    void aWindowThatLeavesTheJournalCancelsAndOneThatIsPutBackAtOnceDoesNot() {
        onFx(() -> {
            a.alerts().show(a.question("A?").build());
            b.alerts().show(b.question("B?").build());
            journal.getChildren().remove(a);
            journal.getChildren().remove(b);
            journal.getChildren().add(b);
        });
        settle();
        assertEquals(List.of("cancelled A?"), a.done);
        assertEquals(List.of(), b.done);
        clickOn(button(b, "Choice1"));
        assertEquals(List.of("saved B?"), b.done);

        onFx(() -> {
            journal.getChildren().add(a);
            a.alerts().show(a.question("Again?").build());
        });
        assertTrue(read(a.alerts()::isAsking), "a window that is back asks again");
    }

    @Test
    void anAnswerToAQuestionThatNoLongerFitsDoesNothingAndSaysSo() {
        int[] version = {1};
        onFx(() -> a.alerts().show(a.question("Discard version 1?",
                StillFits.unchanged(() -> version[0], "The document has changed since.")).build()));
        settle();
        version[0] = 2;
        clickOn(button(a, "Choice1"));
        assertEquals(List.of("cancelled Discard version 1?"), a.done);
        assertEquals(List.of("Nothing was done. The document has changed since."), noteTexts(a));
        assertEquals("Document A", recorded.getLast().getAlertTitle());
        assertTrue(recorded.getLast().isAdvisory(), "no dialog says it again");
    }

    @Test
    void anAnswerThatCannotBeCheckedDoesNothing() {
        onFx(() -> a.alerts().show(a.question("A?", new StillFits() {
            private boolean asked;

            @Override
            public java.util.Optional<String> whyNot() {
                if (asked) {
                    throw new IllegalStateException("the store is closed");
                }
                asked = true;                                       // the check before it is shown
                return java.util.Optional.empty();
            }
        }).build()));
        settle();
        clickOn(button(a, "Choice1"));
        assertEquals(List.of("cancelled A?"), a.done);
    }

    @Test
    void aSecondQuestionWaitsForTheFirstAndTheSameOneIsNotAskedTwice() {
        int[] version = {1};
        onFx(() -> {
            a.alerts().show(a.question("One?").build());
            a.alerts().show(a.question("Two?", StillFits.when(() -> version[0] == 1, "changed")).build());
            a.alerts().show(a.question("Three?").build());
            a.alerts().show(a.question("One?").build());
        });
        settle();
        assertEquals("One?", read(a.alerts()::getQuestion));
        assertEquals(2, read(a.alerts()::waitingCount));
        assertEquals(List.of("cancelled One?"), a.done, "the second asking of One? is not shown");

        version[0] = 2;                                             // Two? no longer fits, and nobody has seen it
        clickOn(button(a, "Choice1"));
        assertEquals("Three?", read(a.alerts()::getQuestion));
        assertEquals(List.of("cancelled One?", "saved One?", "cancelled Two?"), a.done);
        assertEquals(List.of(), noteTexts(a));
    }

    @Test
    void whatAnAnswerAsksComesBeforeWhatWaited() {
        onFx(() -> {
            a.alerts().show(KlCardAlert.question("Commit?", StillFits.ALWAYS)
                    .choice("Commit", () -> a.alerts().show(a.question("Push?").build())).build());
            a.alerts().show(a.question("Other?").build());
        });
        settle();
        clickOn(button(a, "Choice1"));
        assertEquals("Push?", read(a.alerts()::getQuestion));
        clickOn(button(a, "Choice1"));
        assertEquals("Other?", read(a.alerts()::getQuestion));
    }

    @Test
    void anAnswerThatFailsLeavesTheNextQuestionToBeAnswered() {
        IllegalStateException failure = new IllegalStateException("could not save");
        List<Throwable> uncaught = new CopyOnWriteArrayList<>();
        onFx(() -> {
            Thread.currentThread().setUncaughtExceptionHandler((thread, thrown) -> uncaught.add(thrown));
            a.alerts().show(KlCardAlert.question("Fails?", StillFits.ALWAYS).choice("Save", () -> {
                throw failure;
            }).build());
            a.alerts().show(a.question("Next?").build());
        });
        settle();
        clickOn(button(a, "Choice1"));
        assertEquals("Next?", read(a.alerts()::getQuestion));
        assertEquals(List.of(failure), uncaught, "the failure goes where every failure goes");
    }

    @Test
    void inASmallWindowTheWordsScrollAndTheButtonsStayInSight() {
        onFx(() -> {
            a.setPrefSize(300, 230);
            a.alerts().show(a.question("Commit the changes to this document and to the two documents that it includes?")
                    .message("They are kept in the knowledge base. ".repeat(12))
                    .destructiveChoice("Commit Without Signing", () -> { }).build());
        });
        settle();
        CardAlertPanel panel = read(() -> panel(a));
        Bounds window = read(() -> a.localToScene(a.getLayoutBounds()));
        for (String id : List.of("Choice1", "Choice2", "Cancel")) {
            Button button = button(a, id);
            Bounds bounds = read(() -> button.localToScene(button.getLayoutBounds()));
            assertTrue(window.contains(bounds), id + " at " + bounds + " is not in " + window);
            assertTrue(read(() -> button.getWidth() >= button.prefWidth(-1) - 0.5), id + " is cut off");
        }
        ScrollPane words = read(() -> (ScrollPane) panel.lookup(".card-alert-scroll"));
        assertTrue(read(() -> words.getContent().getLayoutBounds().getHeight() > words.getViewportBounds().getHeight()),
                "the words need the scroll bar");
        assertTrue(read(() -> words.getHeight() >= 40), "a few lines are in sight");
    }

    @Test
    void theQuestionMovesAndGrowsWithItsWindow() {
        onFx(() -> a.alerts().show(a.question("A?").build()));
        settle();
        Point2D before = read(() -> panel(a).localToScene(0, 0));
        onFx(() -> a.relocate(60, 40));
        settle();
        assertEquals(before.add(40, 20), read(() -> panel(a).localToScene(0, 0)));
        onFx(() -> a.setPrefSize(700, 500));
        settle();
        assertEquals(before.add(40 + 110, 20), read(() -> panel(a).localToScene(0, 0)), "in the middle again");
    }

    @Test
    void aNoteLetsPressesThroughAndIsNotAQuestion() {
        onFx(() -> {
            a.alerts().note(KlCardAlerts.Note.SUCCESS, "Saved.");
            a.alerts().note(KlCardAlerts.Note.ERROR, "The copy was not saved.");
        });
        settle();
        assertEquals(List.of("Saved.", "The copy was not saved."), noteTexts(a));
        assertFalse(read(a.alerts()::isAsking));
        assertEquals(List.of("The copy was not saved."),
                recorded.stream().map(AlertObject::getAlertDescription).toList(), "only the error is worth finding again");
        clickOn(a.work);
        assertEquals(List.of("worked"), a.done);

        onFx(() -> List.of("1", "2", "3").forEach(text -> a.alerts().note(KlCardAlerts.Note.INFORMATION, text)));
        assertEquals(List.of("1", "2", "3"), noteTexts(a), "the oldest makes room");
        assertTrue(AlertNotes.timeToRead("Saved.").toSeconds() >= 4);
        assertTrue(AlertNotes.timeToRead("x".repeat(5_000)).toSeconds() <= 15);
    }

    @Test
    void anyThreadCanAskAndTell() {
        a.alerts().show(a.question("From a worker?").build());
        a.alerts().note(KlCardAlerts.Note.SUCCESS, "Done.");
        settle();
        assertEquals("From a worker?", read(a.alerts()::getQuestion));
        assertEquals(List.of("Done."), noteTexts(a));
    }

    @Test
    void aScreenReaderIsToldWhatAsksAndWhere() {
        onFx(() -> {
            a.alerts().show(a.question("Discard 3 edits?").tone(KlCardAlert.Tone.WARNING)
                    .message("They cannot be brought back.").build());
        });
        CardAlertPanel panel = read(() -> panel(a));
        assertEquals("Warning about Document A: Discard 3 edits? They cannot be brought back.", panel.getAccessibleText());
        assertEquals("Discard 3 edits?", button(a, "Choice1").getAccessibleHelp());
    }

    @Test
    void escapeAnswersTheQuestionAndLeavesAFigureThatFillsAnotherWindow() {
        List<String> closed = new ArrayList<>();
        onFx(() -> {
            KlExpansionOverlay figure = new KlExpansionOverlay(b, new Pane(new Label("A figure")), () -> closed.add("figure"));
            figure.expand();
            a.alerts().show(a.question("A?").build());
        });
        settle();
        clickOn(panel(a));
        type(KeyCode.ESCAPE);
        assertEquals(List.of("cancelled A?"), a.done);
        assertEquals(List.of(), closed);
    }

    @Test
    void theWordsCanBeCopied() {
        onFx(() -> a.alerts().show(KlCardAlert.statement(KlCardAlert.Tone.ERROR, "The document was not saved.")
                .message("The folder letters is read only.").details("java.nio.file.AccessDeniedException").build()));
        settle();
        List<AlertText> words = read(() -> panel(a).lookupAll(".card-alert-text").stream()
                .map(AlertText.class::cast).toList());
        assertEquals(List.of("The document was not saved.", "The folder letters is read only."),
                read(() -> words.stream().map(AlertText::toCopy).toList()));
        Bounds text = read(() -> words.get(1).localToScene(words.get(1).getLayoutBounds()));
        doubleClickAt(text.getMinX() + 40, text.getMinY() + 8);
        assertEquals("folder", read(() -> words.get(1).toCopy()), "a double-click selects the word");
        clickOn(button(a, "Cancel"));
        assertFalse(read(a.alerts()::isAsking));
        assertEquals("The document was not saved.\nThe folder letters is read only.",
                recorded.getLast().getAlertDescription());
    }

    @Test
    void theNearestWindowIsFoundFromInsideIt() {
        assertSame(a.alerts(), read(() -> KlCardAlerts.nearest(a.work).orElseThrow()));
        assertTrue(read(() -> KlCardAlerts.nearest(journal).isEmpty()));
        assertTrue(read(() -> KlCardAlerts.nearest(null).isEmpty()));
    }

    @Test
    void aClosedWindowIsReleased() throws InterruptedException {
        WeakReference<Window> released = new WeakReference<>(a);
        onFx(() -> {
            a.alerts().show(a.question("A?").build());
            a.alerts().note(KlCardAlerts.Note.SUCCESS, "Saved.");
            a.text.requestFocus();
        });
        settle();
        onFx(() -> {
            journal.getChildren().remove(a);
            b.text.requestFocus();
        });
        a = null;
        settle();
        for (int i = 0; i < 50 && released.get() != null; i++) {
            System.gc();
            onFx(() -> clickless(b));
            Thread.sleep(50);
        }
        assertNull(released.get(), "nothing outside the window keeps it");
    }

    /*******************************************************************************
     *  Reading and driving the scene                                              *
     ******************************************************************************/

    /** A pulse with a change in it, after which the scene lets go of what it last drew. */
    private void clickless(Window window) {
        window.setOpacity(window.getOpacity() == 1 ? 0.99 : 1);
        robot.mouseMove(stage.getX() + 1030, stage.getY() + 740);
    }

    private static CardAlertPanel panel(Window window) {
        return assertNotNullPanel(window.alerts().panel());
    }

    private static CardAlertPanel assertNotNullPanel(CardAlertPanel panel) {
        assertNotNull(panel, "no question is open");
        return panel;
    }

    private Button button(Window window, String suffix) {
        return read(() -> (Button) panel(window).lookup("#cardAlert" + suffix));
    }

    private List<String> noteTexts(Window window) {
        return read(() -> {
            Set<Node> notes = window.lookupAll(".card-alert-note");
            return notes.stream().map(note -> ((Label) note).getText()).toList();
        });
    }

    private void clickOn(Node node) {
        Bounds bounds = read(() -> {
            // A panel's middle may be a word of it; its corner is the panel itself.
            Bounds all = node.localToScene(node.getLayoutBounds());
            return node instanceof CardAlertPanel ? new BoundingBox(all.getMinX() + 6, all.getMinY() + 6, 0, 0) : all;
        });
        clickAt(bounds.getCenterX(), bounds.getCenterY());
    }

    private void drag(double fromX, double fromY, double toX, double toY) {
        double left = read(() -> stage.getX() + stage.getScene().getX());
        double top = read(() -> stage.getY() + stage.getScene().getY());
        onFx(() -> robot.mouseMove(left + fromX, top + fromY));
        onFx(() -> robot.mousePress(MouseButton.PRIMARY));
        onFx(() -> robot.mouseMove(left + (fromX + toX) / 2, top + (fromY + toY) / 2));
        onFx(() -> robot.mouseMove(left + toX, top + toY));
        onFx(() -> robot.mouseRelease(MouseButton.PRIMARY));
        settle();
    }

    private void clickAt(double sceneX, double sceneY) {
        click(sceneX, sceneY, 1);
    }

    /** Both presses in one turn, so that they are a double-click on a slow machine too. */
    private void doubleClickAt(double sceneX, double sceneY) {
        click(sceneX, sceneY, 2);
    }

    private void click(double sceneX, double sceneY, int times) {
        onFx(() -> {
            robot.mouseMove(stage.getX() + stage.getScene().getX() + sceneX, stage.getY() + stage.getScene().getY() + sceneY);
            for (int i = 0; i < times; i++) {
                robot.mouseClick(MouseButton.PRIMARY);
            }
        });
        settle();
    }

    private void type(KeyCode... codes) {
        for (KeyCode code : codes) {
            onFx(() -> press(code));
            settle();
        }
    }

    /** One key, pressed and let go, for what has the keyboard. On the JavaFX thread. */
    private void press(KeyCode code) {
        Node owner = stage.getScene().getFocusOwner();
        String character = switch (code) {
            case ENTER -> "\r";
            case ESCAPE -> "";
            case BACK_SPACE -> "\b";
            default -> code.getChar().toLowerCase();
        };
        Event.fireEvent(owner, new KeyEvent(KeyEvent.KEY_PRESSED, "", character, code, false, false, false, false));
        Node after = stage.getScene().getFocusOwner();
        Event.fireEvent(after, new KeyEvent(KeyEvent.KEY_TYPED, character, "", KeyCode.UNDEFINED, false, false, false, false));
        Event.fireEvent(after, new KeyEvent(KeyEvent.KEY_RELEASED, "", character, code, false, false, false, false));
    }

    /** So that the next press counts as a press of its own. */
    private static void waitOutDoubleClick() {
        try {
            Thread.sleep(600);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    private static void waitUntilKeysAnswer() {
        try {
            Thread.sleep(CardAlertPanel.SETTLE_MILLIS + 20);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Lets what was put off to a later turn or to the next layout happen. */
    private static void settle() {
        for (int i = 0; i < 3; i++) {
            CompletableFuture<Void> drawn = new CompletableFuture<>();
            onFx(() -> {
                Runnable[] listener = new Runnable[1];
                javafx.stage.Window.getWindows().stream().findFirst().ifPresentOrElse(window -> {
                    Scene scene = window.getScene();
                    listener[0] = () -> {
                        scene.removePostLayoutPulseListener(listener[0]);
                        drawn.complete(null);
                    };
                    scene.addPostLayoutPulseListener(listener[0]);
                    Platform.requestNextPulse();
                }, () -> drawn.complete(null));
            });
            drawn.orTimeout(AT_MOST_SECONDS, TimeUnit.SECONDS).join();
        }
    }

    private static void onFx(Runnable body) {
        read(() -> {
            body.run();
            return null;
        });
    }

    private static <T> T read(Supplier<T> body) {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(body.get());
            } catch (Throwable t) {
                result.completeExceptionally(t);
            }
        });
        return result.orTimeout(AT_MOST_SECONDS, TimeUnit.SECONDS).join();
    }
}
