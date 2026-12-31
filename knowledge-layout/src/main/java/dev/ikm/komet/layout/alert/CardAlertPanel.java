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

import javafx.geometry.Orientation;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The panel that shows a {@link KlCardAlert}: its mark and words, what it asks to be filled in, and its
 * buttons. {@link KlCardAlerts} puts it over a window and hears the answer.
 *
 * <p>In less room than it needs, the words scroll and the buttons stay in sight, one under another when
 * they do not fit beside each other.</p>
 *
 * <p>Return and Escape are heard here, on the panel, and go no further. They are not made the scene's
 * default and cancel buttons, because a scene has one of each for all the windows of a journal.</p>
 */
final class CardAlertPanel extends Region {

    /**
     * How long after the panel took the focus by itself Return, Escape and the space bar do nothing. A
     * person who was typing as the question appeared did not mean the key for it.
     */
    static final long SETTLE_MILLIS = 300;

    private static final double PREF_WIDTH = 420;
    private static final double MOST_WIDTH = 600;
    /** The least height of the scrolled words: about three lines. */
    private static final double LEAST_WORDS = 54;
    private static final double GAP = 14;

    private final KlCardAlert alert;
    private final Consumer<KlCardAlert.Choice> onAnswer;
    private final VBox words = new VBox();
    private final ScrollPane scroll = new ScrollPane(words);
    private final FlowPane buttons = new FlowPane(8, 8);
    private Button defaultButton;
    private long quietUntil = Long.MIN_VALUE;
    private Node keysAt;
    private int caretAt;

    /**
     * @param alert      what to show
     * @param windowName the name of the window it is about, for a screen reader
     * @param onAnswer   called with the choice the person made
     */
    CardAlertPanel(KlCardAlert alert, String windowName, Consumer<KlCardAlert.Choice> onAnswer) {
        this.alert = alert;
        this.onAnswer = onAnswer;
        setId(alert.id());
        getStyleClass().addAll("card-alert", alert.tone().styleClass());

        buildWords();
        buildButtons();
        getChildren().addAll(scroll, buttons);

        // A screen reader reads the panel when the panel gets the focus, and its buttons as the person
        // moves to them; each button says again what it answers.
        String about = alert.tone().spoken() + (windowName.isBlank() ? "" : " about " + windowName) + ": "
                + alert.heading() + (alert.message().isEmpty() ? "" : " " + alert.message());
        setAccessibleRole(AccessibleRole.DIALOG);
        setAccessibleText(about);
        buttons.getChildren().forEach(button -> button.setAccessibleHelp(alert.heading()));

        addEventFilter(MouseEvent.MOUSE_PRESSED, event -> notePlaceOfKeys());
        addEventFilter(MouseEvent.MOUSE_RELEASED, event -> keepKeysInField());
        addEventFilter(KeyEvent.ANY, this::dropKeyMeantForElsewhere);
        addEventHandler(KeyEvent.KEY_PRESSED, this::onKeyPressed);
    }

    private void buildWords() {
        Label mark = new Label(alert.tone().mark());
        mark.getStyleClass().add("card-alert-mark-character");
        StackPane badge = new StackPane(mark);
        badge.getStyleClass().add("card-alert-mark");

        VBox said = new VBox(6, new AlertText(alert.heading(), "card-alert-heading"));
        if (!alert.message().isEmpty()) {
            said.getChildren().add(new AlertText(alert.message(), "card-alert-message"));
        }
        said.setMinWidth(0);
        HBox.setHgrow(said, Priority.ALWAYS);
        HBox top = new HBox(12, badge, said);

        words.getStyleClass().add("card-alert-body");
        words.getChildren().add(top);
        words.getChildren().addAll(alert.content());
        alert.details().ifPresent(this::addDetails);

        scroll.getStyleClass().add("card-alert-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setFocusTraversable(false);
    }

    private void addDetails(String details) {
        TextArea area = new TextArea(details);
        area.setEditable(false);
        area.setPrefRowCount(7);
        area.getStyleClass().add("card-alert-details");
        area.setVisible(false);
        area.managedProperty().bind(area.visibleProperty());
        Button toggle = new Button("Show Details");
        toggle.setId(alert.id() + "Details");
        toggle.getStyleClass().add("card-alert-link");
        toggle.setOnAction(event -> {
            area.setVisible(!area.isVisible());
            toggle.setText(area.isVisible() ? "Hide Details" : "Show Details");
            requestLayout();
        });
        words.getChildren().addAll(toggle, area);
    }

    /** The buttons in the order the operating system has them, so that the usual answer is where a hand expects it. */
    private void buildButtons() {
        buttons.getStyleClass().add("card-alert-buttons");
        KlCardAlert.Choice usual = alert.defaultChoice();
        List<Button> others = new ArrayList<>();
        int number = 0;
        for (KlCardAlert.Choice choice : alert.choices()) {
            Button button = button(choice, alert.id() + "Choice" + ++number);
            if (choice == usual) {
                defaultButton = button;
            } else {
                others.add(button);
            }
        }
        Button cancel = button(alert.cancel(), alert.id() + "Cancel");
        List<Button> ordered = new ArrayList<>();
        boolean usualFirst = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        if (defaultButton == null) {
            defaultButton = cancel;
            ordered.addAll(others);
            ordered.add(cancel);
        } else if (usualFirst) {
            ordered.add(defaultButton);
            ordered.addAll(others);
            ordered.add(cancel);
        } else {
            ordered.addAll(others);
            ordered.add(cancel);
            ordered.add(defaultButton);
        }
        defaultButton.getStyleClass().add("card-alert-default");
        buttons.getChildren().setAll(ordered);
    }

    private Button button(KlCardAlert.Choice choice, String id) {
        Button button = new Button(choice.label());
        button.setId(id);
        button.getStyleClass().add("card-alert-button");
        if (choice.destructive()) {
            button.getStyleClass().add("card-alert-destructive");
        }
        button.setMinWidth(USE_PREF_SIZE);
        if (choice.available() != null) {
            button.disableProperty().bind(choice.available().map(available -> !available));
        }
        button.setOnAction(event -> onAnswer.accept(choice));
        return button;
    }

    /** @return what the panel shows */
    KlCardAlert alert() {
        return alert;
    }

    /**
     * Gives the panel the keyboard: its first field, with its text selected so that typing replaces it, or
     * the panel itself. Not a button, or the space bar meant for a document would press it.
     *
     * @param asked whether the person asked for this, as by a press on the panel; when not, the keys that
     *              answer are left out for a moment
     */
    void takeFocus(boolean asked) {
        quietUntil = asked ? Long.MIN_VALUE : System.nanoTime() + SETTLE_MILLIS * 1_000_000;
        Node field = alert.firstField().filter(node -> !node.isDisabled()).orElse(null);
        if (field != null && field.getScene() == null) {
            applyCss();                                         // draws the scroll pane, which puts its content in the scene
        }
        if (field == null || field.getScene() == null) {
            requestFocus();
            return;
        }
        field.requestFocus();
        if (field instanceof TextField text) {
            text.selectAll();
        }
    }

    /** Before a press moves the focus: which field had the keys, and where in it. */
    private void notePlaceOfKeys() {
        Node owner = getScene().getFocusOwner();
        keysAt = alert.content().stream().anyMatch(node -> KlCardAlerts.isWithin(owner, node)) ? owner : null;
        caretAt = keysAt instanceof TextInputControl text ? text.getCaretPosition() : 0;
    }

    /** A press on the words or beside them leaves the keys in the field, unless it selected words to copy. */
    private void keepKeysInField() {
        Node owner = getScene() == null ? null : getScene().getFocusOwner();
        if (owner != scroll && !(owner instanceof AlertText said && !said.hasSelection())) {
            return;
        }
        if (keysAt == null) {
            takeFocus(true);
            return;
        }
        keysAt.requestFocus();
        if (keysAt instanceof TextInputControl text) {
            text.positionCaret(caretAt);                        // a field that gets the focus selects its text
        }
    }

    private void dropKeyMeantForElsewhere(KeyEvent event) {
        if (System.nanoTime() >= quietUntil) {
            return;
        }
        boolean typed = event.getEventType() == KeyEvent.KEY_TYPED;
        boolean space = typed ? " ".equals(event.getCharacter()) : event.getCode() == KeyCode.SPACE;
        boolean answers = typed
                ? "\r".equals(event.getCharacter()) || "\n".equals(event.getCharacter())
                : event.getCode() == KeyCode.ENTER || event.getCode() == KeyCode.ESCAPE;
        // A space presses a button that has the focus. In a text field it is a part of what is typed.
        if (answers || space && !(event.getTarget() instanceof TextInputControl)) {
            event.consume();
        }
    }

    private void onKeyPressed(KeyEvent event) {
        if (event.getCode() == KeyCode.ESCAPE) {
            event.consume();
            onAnswer.accept(alert.cancel());
        } else if (event.getCode() == KeyCode.ENTER) {
            event.consume();
            // Where Return presses the button that has the focus, that button has had the key already.
            defaultButton.fire();                               // does nothing while the button is disabled
        }
    }

    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    @Override
    protected double computePrefWidth(double height) {
        double widest = alert.content().stream().mapToDouble(node -> node.prefWidth(-1)).max().orElse(0);
        return Math.clamp(widest + snappedLeftInset() + snappedRightInset(), PREF_WIDTH, MOST_WIDTH);
    }

    @Override
    protected double computePrefHeight(double width) {
        double inside = inside(width);
        // One more than the words need, or rounding gives them a scroll bar.
        return snappedTopInset() + Math.ceil(words.prefHeight(inside)) + 1 + GAP + Math.ceil(buttons.prefHeight(inside))
                + snappedBottomInset();
    }

    @Override
    protected double computeMinHeight(double width) {
        double inside = inside(width);
        return snappedTopInset() + Math.min(LEAST_WORDS, Math.ceil(words.prefHeight(inside)) + 1) + GAP
                + Math.ceil(buttons.prefHeight(inside)) + snappedBottomInset();
    }

    private double inside(double width) {
        return Math.max(1, (width < 0 ? computePrefWidth(-1) : width) - snappedLeftInset() - snappedRightInset());
    }

    @Override
    protected void layoutChildren() {
        double left = snappedLeftInset();
        double top = snappedTopInset();
        double inside = inside(getWidth());
        double buttonsHeight = Math.ceil(buttons.prefHeight(inside));
        double wordsHeight = Math.max(0, getHeight() - top - snappedBottomInset() - GAP - buttonsHeight);
        scroll.resizeRelocate(left, top, inside, wordsHeight);
        buttons.resizeRelocate(left, top + wordsHeight + GAP, inside, buttonsHeight);
    }
}
