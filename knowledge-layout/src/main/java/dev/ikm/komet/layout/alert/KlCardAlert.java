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

import javafx.beans.binding.Bindings;
import javafx.beans.value.ObservableValue;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputControl;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A question or an error about one window, for {@link KlCardAlerts#show} to put over that window.
 *
 * <pre>{@code
 * KlCardAlerts.on(window).show(KlCardAlert
 *         .question("Discard 3 edits?", StillFits.unchanged(this::version, "The document has changed since."))
 *         .message("They cannot be brought back.")
 *         .destructiveChoice("Discard", this::discard)
 *         .cancel("Keep Edits")
 *         .build());
 * }</pre>
 *
 * <p>Each alert gets exactly one answer: one of its choices, or Cancel. Escape is Cancel, and so is
 * closing the window.</p>
 */
public final class KlCardAlert {

    /** What an alert is, which gives it its mark and colour. */
    public enum Tone {
        /** Komet needs an answer before it goes on. */
        QUESTION("Question", "?", "question"),
        /** An answer can lose something, or something is not as it should be. */
        WARNING("Warning", "!", "warning"),
        /** Something the person asked for was not done. */
        ERROR("Error", "!", "error");

        private final String spoken;
        private final String mark;
        private final String styleClass;

        Tone(String spoken, String mark, String styleClass) {
            this.spoken = spoken;
            this.mark = mark;
            this.styleClass = styleClass;
        }

        /** @return the tone in a word, for a screen reader */
        String spoken() {
            return spoken;
        }

        /** @return the character drawn in the alert's mark */
        String mark() {
            return mark;
        }

        /** @return the style class that gives the mark its colour */
        String styleClass() {
            return styleClass;
        }
    }

    /**
     * One answer to a question.
     *
     * @param label       the button's text: what happens, in one to three words ("Save", "Don't Save")
     * @param destructive whether the answer loses something that cannot be brought back; such an answer
     *                    is never the one that Return gives
     * @param available   whether the answer can be given now, or null when it always can
     * @param action      what the answer does, run on the JavaFX thread
     */
    record Choice(String label, boolean destructive, ObservableValue<Boolean> available, Runnable action) {
    }

    private final String id;
    private final Tone tone;
    private final String heading;
    private final String message;
    private final String details;
    private final List<Node> content;
    private final Node firstField;
    private final List<Choice> choices;
    private final Choice cancel;
    private final StillFits stillFits;

    private KlCardAlert(Builder builder) {
        this.id = builder.id;
        this.tone = builder.tone;
        this.heading = builder.heading;
        this.message = builder.message;
        this.details = builder.details;
        this.content = List.copyOf(builder.content);
        this.firstField = builder.firstField;
        this.choices = List.copyOf(builder.choices);
        this.cancel = new Choice(builder.cancelLabel != null ? builder.cancelLabel
                : builder.choices.isEmpty() ? "Close" : "Cancel", false, null, builder.cancelAction);
        this.stillFits = builder.stillFits;
    }

    /**
     * Starts a question. A question must say how to tell whether it still fits, since other work goes on
     * while it is open; {@link StillFits#ALWAYS} says that nothing else can change what it is about.
     *
     * @param heading   the question, as a sentence ("Discard 3 edits?")
     * @param stillFits the check made when the answer comes
     * @return a builder, to which the choices are added
     */
    public static Builder question(String heading, StillFits stillFits) {
        return new Builder(Tone.QUESTION, heading, stillFits);
    }

    /**
     * Starts an alert that only says something, with one button to close it: something the person must have
     * seen before going on in this window. What need not be seen now is a {@linkplain KlCardAlerts#note
     * note}.
     *
     * @param tone    what it is
     * @param heading what happened, as a sentence ("The document was not saved.")
     * @return a builder
     */
    public static Builder statement(Tone tone, String heading) {
        return new Builder(tone, heading, StillFits.ALWAYS);
    }

    /**
     * Whether every one of some fields has text, for a choice that needs them.
     *
     * @param fields the fields
     * @return true while none of them is blank
     */
    public static ObservableValue<Boolean> filled(TextInputControl... fields) {
        ObservableValue<?>[] texts = List.of(fields).stream().map(TextInputControl::textProperty)
                .toArray(ObservableValue[]::new);
        return Bindings.createBooleanBinding(
                () -> List.of(fields).stream().noneMatch(field -> field.getText() == null || field.getText().isBlank()),
                texts);
    }

    /** @return the id of the panel in the scene */
    String id() {
        return id;
    }

    /** @return what the alert is */
    Tone tone() {
        return tone;
    }

    /** @return the alert's first line */
    public String heading() {
        return heading;
    }

    /** @return the alert's text, or an empty string */
    public String message() {
        return message;
    }

    /** @return text shown only on request, such as an exception, or empty */
    Optional<String> details() {
        return Optional.ofNullable(details);
    }

    /** @return what is shown between the text and the buttons */
    List<Node> content() {
        return content;
    }

    /** @return the field to type in first, or empty */
    Optional<Node> firstField() {
        return Optional.ofNullable(firstField);
    }

    /** @return the answers other than Cancel, in order */
    List<Choice> choices() {
        return choices;
    }

    /** @return the answer Escape gives */
    Choice cancel() {
        return cancel;
    }

    /** @return the answer Return gives: the first that loses nothing, and Cancel when each of them does */
    Choice defaultChoice() {
        return choices.stream().filter(choice -> !choice.destructive()).findFirst().orElse(cancel);
    }

    /** @return why the alert no longer fits, or empty */
    Optional<String> whyNot() {
        return stillFits.whyNot();
    }

    /** Whether another alert reads the same, so that a person would be told or asked the same thing twice. */
    boolean readsAs(KlCardAlert other) {
        return tone == other.tone && heading.equals(other.heading) && message.equals(other.message)
                && choices.stream().map(Choice::label).toList().equals(other.choices.stream().map(Choice::label).toList());
    }

    /** Puts a {@link KlCardAlert} together. */
    public static final class Builder {

        private static final Runnable NOTHING = () -> { };

        private Tone tone;
        private final String heading;
        private final StillFits stillFits;
        private String id = "cardAlert";
        private String message = "";
        private String details;
        private final List<Node> content = new ArrayList<>();
        private Node firstField;
        private final List<Choice> choices = new ArrayList<>();
        private String cancelLabel;
        private Runnable cancelAction = NOTHING;

        private Builder(Tone tone, String heading, StillFits stillFits) {
            this.tone = Objects.requireNonNull(tone, "tone is null");
            this.heading = Objects.requireNonNull(heading, "heading is null");
            this.stillFits = Objects.requireNonNull(stillFits, "stillFits is null");
        }

        /**
         * @param id the panel's id in the scene, for a test or the UI driver to find it by. The buttons are
         *           {@code <id>Cancel} and {@code <id>Choice1}, {@code <id>Choice2} and so on
         * @return this builder
         */
        public Builder id(String id) {
            this.id = Objects.requireNonNull(id, "id is null");
            return this;
        }

        /**
         * @param tone what the question is, when it is more than a question
         * @return this builder
         */
        public Builder tone(Tone tone) {
            this.tone = Objects.requireNonNull(tone, "tone is null");
            return this;
        }

        /**
         * @param message what the person needs to know to answer, in a sentence or two
         * @return this builder
         */
        public Builder message(String message) {
            this.message = message == null ? "" : message;
            return this;
        }

        /**
         * @param details text for the person who asks for it, such as an exception's; shown by a button
         * @return this builder
         */
        public Builder details(String details) {
            this.details = details == null || details.isBlank() ? null : details;
            return this;
        }

        /**
         * Adds a field to type in, under its label. The first field added has the focus when the question
         * has it. The action of the answer reads the field.
         *
         * @param label the field's label
         * @param field the field
         * @return this builder
         */
        public Builder field(String label, TextInputControl field) {
            Label name = new Label(label);
            name.getStyleClass().add("card-alert-field-label");
            name.setLabelFor(field);
            content.add(name);
            content.add(field);
            if (firstField == null) {
                firstField = field;
            }
            return this;
        }

        /**
         * Adds anything else between the text and the buttons, such as a list to choose from.
         *
         * @param node what to show
         * @return this builder
         */
        public Builder content(Node node) {
            content.add(Objects.requireNonNull(node, "node is null"));
            return this;
        }

        /**
         * Adds an answer. The first answer that loses nothing is the one Return gives.
         *
         * @param label  the button's text
         * @param action what the answer does
         * @return this builder
         */
        public Builder choice(String label, Runnable action) {
            return choice(label, null, action);
        }

        /**
         * Adds an answer that can be given only at times.
         *
         * @param label     the button's text
         * @param available whether it can be given now, such as {@link #filled}
         * @param action    what the answer does
         * @return this builder
         */
        public Builder choice(String label, ObservableValue<Boolean> available, Runnable action) {
            choices.add(new Choice(Objects.requireNonNull(label, "label is null"), false, available,
                    Objects.requireNonNull(action, "action is null")));
            return this;
        }

        /**
         * Adds an answer that loses something that cannot be brought back. Return never gives it.
         *
         * @param label  the button's text
         * @param action what the answer does
         * @return this builder
         */
        public Builder destructiveChoice(String label, Runnable action) {
            choices.add(new Choice(Objects.requireNonNull(label, "label is null"), true, null,
                    Objects.requireNonNull(action, "action is null")));
            return this;
        }

        /**
         * Names the button that changes nothing, when "Cancel" does not say it well ("Keep Edits").
         *
         * @param label the button's text
         * @return this builder
         */
        public Builder cancel(String label) {
            return cancel(label, NOTHING);
        }

        /**
         * Names the button that changes nothing, and says what else Cancel does. It runs for Escape, for the
         * button, when the window closes, and when the question no longer fits. So it must only put back
         * what asking the question changed, such as a mark on the block asked about.
         *
         * @param label  the button's text
         * @param action what Cancel does
         * @return this builder
         */
        public Builder cancel(String label, Runnable action) {
            this.cancelLabel = Objects.requireNonNull(label, "label is null");
            this.cancelAction = Objects.requireNonNull(action, "action is null");
            return this;
        }

        /** @return the alert */
        public KlCardAlert build() {
            return new KlCardAlert(this);
        }
    }
}
