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

import dev.ikm.tinkar.common.alert.AlertObject;
import dev.ikm.tinkar.common.alert.AlertStreams;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.event.EventHandler;
import javafx.event.EventTarget;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.input.DragEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.util.Subscription;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * What one window on a journal tells or asks the person: notes that go away by themselves, and questions
 * that block this window and no other. A window is any {@link Pane} on a journal, a card or a concept
 * window alike; each has one of these, found with {@link #on} or, from something inside the window, with
 * {@link #nearest}.
 *
 * <p>While a question is open:</p>
 * <ul>
 *   <li>The window can be moved, resized and closed, and its text can be read. Closing it is Cancel.</li>
 *   <li>Its other controls and its content take no press and no key.</li>
 *   <li>Return and Escape answer it only while the focus is in this window. A question takes the focus
 *       only when the focus is in this window already, so it never takes the keyboard from a person
 *       who is typing in another.</li>
 *   <li>A second question for the same window waits until the first is answered. One that reads the same
 *       as a question that is open or waiting is not asked again: it gets Cancel at once.</li>
 *   <li>{@link #questionProperty()} has the question, so that a list of windows can mark this one.</li>
 * </ul>
 *
 * <p>When the answer comes, {@link StillFits the question is checked} again. If it no longer fits, nothing
 * is done and a note says so.</p>
 *
 * <p>A window that is closed gets Cancel for its questions, and so does a question asked of it afterwards.
 * Closed means that {@link #close()} was called, or that the window left the scene.</p>
 *
 * <p>{@link #show}, {@link #note} and {@link #close} can be called on any thread; everything else, and
 * every action, is for the JavaFX thread.</p>
 */
public final class KlCardAlerts {

    private static final Logger LOG = LoggerFactory.getLogger(KlCardAlerts.class);

    /** What a note tells of. */
    public enum Note {
        /** Something is so, and nothing was asked for. */
        INFORMATION("information"),
        /** What the person asked for was done. */
        SUCCESS("success"),
        /** Something was not done, or not wholly. Also put on the list of warnings and errors. */
        WARNING("warning"),
        /** Something failed. Also put on the list of warnings and errors. */
        ERROR("error");

        private final String styleClass;

        Note(String styleClass) {
            this.styleClass = styleClass;
        }

        /** @return the style class that gives the note its colour */
        String styleClass() {
            return styleClass;
        }

        /** @return whether the note is worth finding again once it has gone from the window */
        boolean isRecorded() {
            return this == WARNING || this == ERROR;
        }
    }

    private enum PropertyKeys {
        /** The {@link KlCardAlerts} of a pane that is a window. */
        CARD_ALERTS
    }

    /** Over the window's content and over a figure grown to fill the window, which is drawn last at 0. */
    private static final double COVER_VIEW_ORDER = -1;
    /** Over the question, so that what became of the last answer can be read beside the next question. */
    private static final double NOTES_VIEW_ORDER = -2;

    private final Pane window;
    private Supplier<String> windowName = () -> "";
    private Region surface;
    private Region bar;
    private Subscription places = Subscription.EMPTY;

    private final ReadOnlyStringWrapper question = new ReadOnlyStringWrapper(this, "question");
    private final Deque<KlCardAlert> waiting = new ArrayDeque<>();
    /** What the action of an answer asks, which comes before what waited already; null when no action runs. */
    private List<KlCardAlert> askedByAnswer;
    private CardAlertPanel panel;
    private AlertCover cover;
    private AlertNotes notes;
    private Node focusBefore;
    private Subscription focusWatch = Subscription.EMPTY;
    private boolean closed;
    private final EventHandler<MouseEvent> onReleased = event -> Platform.runLater(this::takeKeysAfterPress);

    private KlCardAlerts(Pane window) {
        this.window = window;
        this.surface = window;
        window.sceneProperty().subscribe((was, now) -> sceneChanged(now));
        followPlaces();
    }

    /*******************************************************************************
     *  Finding a window's alerts                                                  *
     ******************************************************************************/

    /**
     * The alerts of a window, made the first time they are asked for.
     *
     * @param window the pane that is the window: what is placed on the journal and moved
     * @return its alerts
     */
    public static KlCardAlerts on(Pane window) {
        Objects.requireNonNull(window, "window is null");
        return (KlCardAlerts) window.getProperties().computeIfAbsent(PropertyKeys.CARD_ALERTS,
                key -> new KlCardAlerts(window));
    }

    /**
     * The alerts of the window that something is in.
     *
     * @param node a node in the window, or the window
     * @return the nearest window's alerts, or empty when the node is in no window that has any: the caller
     * then has no window to ask in, and asks in a dialog
     */
    public static Optional<KlCardAlerts> nearest(Node node) {
        for (Node at = node; at != null; at = at.getParent()) {
            if (at.hasProperties() && at.getProperties().get(PropertyKeys.CARD_ALERTS) instanceof KlCardAlerts alerts) {
                return Optional.of(alerts);
            }
        }
        return Optional.empty();
    }

    /**
     * Whether an event is for a question that is open: its panel or something in it. What listens to keys
     * for a whole scene leaves such an event alone, or Escape would close something else first.
     *
     * @param target the event's target
     * @return whether it is in the panel of a question
     */
    public static boolean isInQuestion(EventTarget target) {
        for (Node at = target instanceof Node node ? node : null; at != null; at = at.getParent()) {
            if (at instanceof CardAlertPanel) {
                return true;
            }
        }
        return false;
    }

    /** Whether a node is another or is somewhere inside it. */
    static boolean isWithin(Node node, Node ancestor) {
        for (Node at = node; at != null; at = at.getParent()) {
            if (at == ancestor) {
                return true;
            }
        }
        return false;
    }

    /** @return the stylesheet of what this package draws */
    static String stylesheet() {
        return Objects.requireNonNull(KlCardAlerts.class.getResource("card-alert.css")).toExternalForm();
    }

    /*******************************************************************************
     *  Fitting the window                                                         *
     ******************************************************************************/

    /**
     * Names the window, for a screen reader and for the list of warnings and errors.
     *
     * @param windowName supplies the window's title, read when it is needed
     * @return these alerts
     */
    public KlCardAlerts named(Supplier<String> windowName) {
        this.windowName = Objects.requireNonNull(windowName, "windowName is null");
        return this;
    }

    /**
     * Says which part of the window a question covers, when that is not the whole pane: a card's body, below
     * the tab that stands over it.
     *
     * @param surface a region inside the window
     * @return these alerts
     */
    public KlCardAlerts covering(Region surface) {
        this.surface = Objects.requireNonNull(surface, "surface is null");
        followPlaces();
        return this;
    }

    /**
     * Keeps the window's title bar out of what a question covers, so that the window can be moved and
     * closed while the question is open. The bar's other controls are the window's to disable, by {@link
     * #questionProperty()}. Called again whenever the window builds a new bar.
     *
     * @param bar the bar at the top of the window
     * @return these alerts
     */
    public KlCardAlerts below(Region bar) {
        this.bar = bar;
        followPlaces();
        return this;
    }

    /*******************************************************************************
     *  Telling and asking                                                         *
     ******************************************************************************/

    /**
     * The question that is open over the window, in words; null when there is none. For what marks the
     * window in a list, and for the controls of the window's own bar.
     *
     * @return the property
     */
    public ReadOnlyStringProperty questionProperty() {
        return question.getReadOnlyProperty();
    }

    /** @return the question that is open over the window, in words, or null */
    public String getQuestion() {
        return question.get();
    }

    /** @return whether a question is open over the window */
    public boolean isAsking() {
        return question.get() != null;
    }

    /**
     * Shows a note at the window that goes away by itself and blocks nothing. A warning or an error is also
     * put on the list of warnings and errors, since the person may be looking elsewhere.
     *
     * @param kind what the note tells of
     * @param text what to say, in a sentence or two
     */
    public void note(Note kind, String text) {
        Objects.requireNonNull(kind, "kind is null");
        Objects.requireNonNull(text, "text is null");
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(() -> note(kind, text));
            return;
        }
        if (kind.isRecorded()) {
            record(text, "");
        }
        if (window.getScene() == null) {
            return;                                                // nobody can see it
        }
        if (notes == null) {
            notes = new AlertNotes(() -> window.getChildren().remove(notes));
            notes.setManaged(false);
            notes.setViewOrder(NOTES_VIEW_ORDER);
        }
        if (!window.getChildren().contains(notes)) {
            window.getChildren().add(notes);
        }
        notes.add(kind, text);
        place();
    }

    /**
     * Shows a question or an error over the window, and returns at once. If one is open already, this one
     * waits for its turn. The alert's own actions hear the answer.
     *
     * @param alert what to show
     */
    public void show(KlCardAlert alert) {
        Objects.requireNonNull(alert, "alert is null");
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(() -> show(alert));
            return;
        }
        if (alert.tone() == KlCardAlert.Tone.ERROR) {
            record(alert.heading(), alert.message());
        }
        if (closed || readsAsAnother(alert)) {
            runAndThen(alert.cancel().action(), this::showNext);
        } else if (askedByAnswer != null) {
            askedByAnswer.add(alert);
        } else {
            waiting.add(alert);
            showNext();
        }
    }

    /**
     * Gives Cancel to the question that is open and to those that wait, and to any asked from now on, as when
     * the window closes. The window's alerts work again once it is in a scene again, or is {@linkplain
     * #reopen() reopened}.
     */
    public void close() {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(this::close);
            return;
        }
        closed = true;
        List<KlCardAlert> open = new ArrayList<>();
        if (panel != null) {
            open.add(panel.alert());
            removePanel();
        }
        open.addAll(waiting);
        waiting.clear();
        if (askedByAnswer != null) {
            open.addAll(askedByAnswer);
            askedByAnswer.clear();
        }
        if (notes != null) {
            notes.clear();
        }
        for (KlCardAlert alert : open) {
            try {
                alert.cancel().action().run();
            } catch (RuntimeException e) {
                // The window is closing: what one question's Cancel could not do keeps none of the others open.
                LOG.error("Cancel of '{}' failed as '{}' closed", alert.heading(), windowName.get(), e);
            }
        }
    }

    /** Takes questions again after {@link #close()}, for a window that stays where it is and is used again. */
    public void reopen() {
        closed = false;
    }

    /*******************************************************************************
     *  One question at a time                                                     *
     ******************************************************************************/

    private boolean readsAsAnother(KlCardAlert alert) {
        return panel != null && panel.alert().readsAs(alert)
                || waiting.stream().anyMatch(alert::readsAs)
                || askedByAnswer != null && askedByAnswer.stream().anyMatch(alert::readsAs);
    }

    /** Shows the next question that still fits, unless one is open. */
    private void showNext() {
        while (panel == null && askedByAnswer == null && !closed && !waiting.isEmpty()) {
            KlCardAlert next = waiting.poll();
            Optional<String> whyNot = whyNot(next);
            if (whyNot.isEmpty()) {
                open(next);
            } else {
                // The person never saw it, so there is nothing to tell them of.
                LOG.info("Question '{}' of '{}' not asked: {}", next.heading(), windowName.get(), whyNot.get());
                runAndThen(next.cancel().action(), () -> { });
            }
        }
    }

    private void answered(KlCardAlert alert, KlCardAlert.Choice choice) {
        if (panel == null || panel.alert() != alert) {
            return;                                                // a second press as the panel went
        }
        boolean hadFocus = window.getScene() != null && isWithin(window.getScene().getFocusOwner(), panel);
        Node before = focusBefore;
        removePanel();
        if (hadFocus) {
            giveFocusBack(before);
        }
        if (choice == alert.cancel()) {
            runAndThen(choice.action(), this::showNext);
            return;
        }
        Optional<String> whyNot = whyNot(alert);
        if (whyNot.isPresent()) {
            note(Note.WARNING, "Nothing was done. " + whyNot.get());
            runAndThen(alert.cancel().action(), this::showNext);
        } else {
            runAndThen(choice.action(), this::showNext);
        }
    }

    /**
     * Runs the action of an answer. What the action asks is asked next, before what waited already: it
     * belongs to what the person is doing. A failure goes on to whatever handles one, once that is in order.
     */
    private void runAndThen(Runnable action, Runnable then) {
        List<KlCardAlert> before = askedByAnswer;
        List<KlCardAlert> asked = new ArrayList<>();
        askedByAnswer = asked;
        try {
            action.run();
        } finally {
            askedByAnswer = before;
            if (before != null) {
                before.addAll(asked);
            } else {
                for (int i = asked.size() - 1; i >= 0; i--) {
                    waiting.addFirst(asked.get(i));
                }
            }
            then.run();
        }
    }

    private Optional<String> whyNot(KlCardAlert alert) {
        try {
            return alert.whyNot();
        } catch (RuntimeException e) {
            LOG.error("Could not check '{}' of '{}'", alert.heading(), windowName.get(), e);
            return Optional.of("Komet could not check what was asked about.");
        }
    }

    /** Puts a warning or an error on the list of warnings and errors, without a dialog. */
    private void record(String heading, String message) {
        String name = windowName.get();
        AlertStreams.getRoot().dispatch(AlertObject.makeAdvisory(name == null || name.isBlank() ? "Komet" : name,
                message.isEmpty() ? heading : heading + "\n" + message));
    }

    /*******************************************************************************
     *  The panel over the window                                                  *
     ******************************************************************************/

    private void open(KlCardAlert alert) {
        String name = windowName.get();
        panel = new CardAlertPanel(alert, name == null ? "" : name, choice -> answered(alert, choice));
        cover = new AlertCover(panel);
        cover.setManaged(false);
        cover.setViewOrder(COVER_VIEW_ORDER);
        window.getChildren().add(cover);
        place();

        Scene scene = window.getScene();
        Node owner = scene == null ? null : scene.getFocusOwner();
        focusBefore = isWithin(owner, window) ? owner : null;
        question.set(alert.heading());                             // disables the bar, which may have the focus
        watchFocus(scene);
        window.addEventFilter(MouseEvent.MOUSE_RELEASED, onReleased);
        if (focusBefore != null) {
            // What the person was working in is covered now, so the keys go to the question. A person at
            // work in another window keeps theirs.
            panel.takeFocus(false);
        }
    }

    private void removePanel() {
        focusWatch.unsubscribe();
        focusWatch = Subscription.EMPTY;
        window.removeEventFilter(MouseEvent.MOUSE_RELEASED, onReleased);
        window.getChildren().remove(cover);
        cover = null;
        panel = null;
        focusBefore = null;
        question.set(null);
    }

    /** Gives the focus back to where it was in the window before the question took it. */
    private void giveFocusBack(Node before) {
        boolean usable = before != null && before.getScene() == window.getScene() && !before.isDisabled();
        (usable ? before : window).requestFocus();
    }

    /** Sends the focus on to the question whenever it comes to something the question covers. */
    private void watchFocus(Scene scene) {
        focusWatch.unsubscribe();
        focusWatch = scene == null ? Subscription.EMPTY : scene.focusOwnerProperty().subscribe((was, owner) -> {
            if (owner != null && isCovered(owner)) {
                // After this change of focus is over: a change inside a change is lost.
                Platform.runLater(() -> {
                    if (panel != null && window.getScene() != null && isCovered(window.getScene().getFocusOwner())) {
                        panel.takeFocus(true);
                    }
                });
            }
        });
    }

    /** A press on the window's bar or edge makes it the one in use, so its question gets the keys. */
    private void takeKeysAfterPress() {
        if (panel != null && window.getScene() != null && !isWithin(window.getScene().getFocusOwner(), panel)) {
            panel.takeFocus(true);
        }
    }

    private boolean isCovered(Node owner) {
        return panel != null && isWithin(owner, window) && !isWithin(owner, panel);
    }

    private void sceneChanged(Scene now) {
        if (now != null) {
            closed = false;
            if (panel != null) {
                watchFocus(now);
            }
            return;
        }
        focusWatch.unsubscribe();
        focusWatch = Subscription.EMPTY;
        // A window put elsewhere on the journal can leave the scene and be back in the same turn.
        Platform.runLater(() -> {
            if (window.getScene() == null) {
                close();
            }
        });
    }

    /*******************************************************************************
     *  Where it goes                                                              *
     ******************************************************************************/

    private void followPlaces() {
        places.unsubscribe();
        places = surface.layoutBoundsProperty().subscribe((was, now) -> place())
                .and(surface.boundsInParentProperty().subscribe((was, now) -> place()));
        if (bar != null) {
            places = places.and(bar.layoutBoundsProperty().subscribe((was, now) -> place()))
                    .and(bar.localToParentTransformProperty().subscribe((was, now) -> place()));
        }
        place();
    }

    private void place() {
        if (cover == null && notes == null) {
            return;
        }
        Bounds area = area();
        if (cover != null) {
            cover.resizeRelocate(area.getMinX(), area.getMinY(), area.getWidth(), area.getHeight());
            cover.requestLayout();
        }
        if (notes != null) {
            notes.resizeRelocate(area.getMinX(), area.getMinY(), area.getWidth(), area.getHeight());
            notes.requestLayout();
        }
    }

    /** What a question covers, in the window's coordinates: the surface inside its border, below the bar. */
    private Bounds area() {
        Bounds all = inWindow(surface);
        Insets border = surface.getBorder() == null ? Insets.EMPTY : surface.getBorder().getInsets();
        double top = all.getMinY() + border.getTop();
        if (bar != null && isWithin(bar, window)) {
            top = Math.max(top, inWindow(bar).getMaxY());
        }
        double left = all.getMinX() + border.getLeft();
        return new BoundingBox(left, top, Math.max(0, all.getMaxX() - border.getRight() - left),
                Math.max(0, all.getMaxY() - border.getBottom() - top));
    }

    private Bounds inWindow(Region region) {
        Bounds bounds = region.getLayoutBounds();
        for (Node at = region; at != null && at != window; at = at.getParent()) {
            bounds = at.localToParent(bounds);
        }
        return bounds;
    }

    /*******************************************************************************
     *  For tests                                                                  *
     ******************************************************************************/

    /** @return the panel that is open, or null */
    CardAlertPanel panel() {
        return panel;
    }

    /** @return how many questions wait behind the one that is open */
    int waitingCount() {
        return waiting.size();
    }

    /**
     * The cover: a shade over what the window shows, which stays readable, with the panel on it. What the
     * window's edges need for a resize is left to them.
     */
    private static final class AlertCover extends Pane {

        /** The inner half of a resize handle, which is on the window's edge. */
        private static final double EDGE = 6;
        private static final double MARGIN = 16;
        /** The least a panel is drawn at. A window smaller than this has a panel that goes past its edges. */
        private static final double LEAST_WIDTH = 240;
        /** The most room above a panel: in a tall window the panel stays near the bar that names the window. */
        private static final double MOST_ABOVE = 72;

        private final CardAlertPanel panel;

        AlertCover(CardAlertPanel panel) {
            this.panel = panel;
            getStyleClass().add("card-alert-cover");
            getStylesheets().add(stylesheet());
            setPickOnBounds(false);                                // see contains
            getChildren().add(panel);
            addEventHandler(MouseEvent.MOUSE_PRESSED, event -> {
                if (event.getTarget() == this || event.getTarget() == panel || !isWithin(getScene().getFocusOwner(), panel)) {
                    panel.takeFocus(true);
                }
            });
            addEventHandler(MouseEvent.ANY, MouseEvent::consume);
            addEventHandler(ScrollEvent.ANY, ScrollEvent::consume);
            addEventHandler(DragEvent.ANY, DragEvent::consume);
            addEventHandler(ContextMenuEvent.ANY, ContextMenuEvent::consume);
        }

        @Override
        public boolean contains(double x, double y) {
            return x >= EDGE && x <= getWidth() - EDGE && y >= 0 && y <= getHeight() - EDGE;
        }

        @Override
        protected void layoutChildren() {
            double width = Math.max(LEAST_WIDTH, Math.min(panel.prefWidth(-1), getWidth() - 2 * MARGIN));
            double height = Math.min(panel.prefHeight(width), Math.max(panel.minHeight(width), getHeight() - 2 * MARGIN));
            double x = Math.max(0, (getWidth() - width) / 2);
            double y = Math.clamp((getHeight() - height) / 2, 0, MOST_ABOVE);
            panel.resizeRelocate(snapPositionX(x), snapPositionY(y), snapSizeX(width), snapSizeY(height));
        }
    }
}
