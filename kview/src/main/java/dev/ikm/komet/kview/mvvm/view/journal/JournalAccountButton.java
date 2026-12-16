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
package dev.ikm.komet.kview.mvvm.view.journal;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.Bounds;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.PopupWindow;

import java.util.Arrays;
import java.util.List;

/**
 * The account button of a journal's header: a disc with the initials of the author who is signed in.
 * Pressed, it opens a small card under it that gives the author's name in full; pressed again, it
 * closes the card.
 */
public class JournalAccountButton extends Button {

    /** How far under the button the card opens. */
    private static final double CARD_OFFSET_Y = 8;

    private final Popup card = new Popup();

    /*=*************************************************************************
     *                                                                         *
     * Constructors                                                            *
     *                                                                         *
     ************************************************************************=*/

    /**
     * Creates the button with no author.
     */
    public JournalAccountButton() {
        getStyleClass().add("journal-account-button");
        textProperty().bind(authorName.map(JournalAccountButton::initials));
        setMnemonicParsing(false);
        setAccessibleText("Account");
        setTooltip(new Tooltip("Account"));

        Label disc = new Label();
        disc.getStyleClass().add("journal-account-disc");
        disc.textProperty().bind(textProperty());
        Label name = new Label();
        name.getStyleClass().add("journal-account-name");
        name.textProperty().bind(authorName);
        Label caption = new Label("Author of your changes");
        caption.getStyleClass().add("journal-account-caption");

        HBox content = new HBox(disc, new VBox(name, caption));
        content.getStyleClass().add("journal-account-card");
        card.getContent().add(content);
        card.setAutoHide(true);
        // The button is at the window's right end, so the card ends where the button does.
        card.setAnchorLocation(PopupWindow.AnchorLocation.CONTENT_TOP_RIGHT);
    }

    /*=*************************************************************************
     *                                                                         *
     * Public API                                                              *
     *                                                                         *
     ************************************************************************=*/

    /**
     * Returns the card that gives the author's name, open only after a press of the button.
     *
     * @return the card
     */
    public Popup getCard() {
        return card;
    }

    /**
     * Opens the card, or closes it while it is open.
     */
    @Override
    public void fire() {
        if (card.isShowing()) {
            card.hide();          // a press on its own button is not one the card closes on by itself
        } else if (!isDisabled()) {
            Bounds bounds = localToScreen(getLayoutBounds());
            card.show(this, bounds.getMaxX(), bounds.getMaxY() + CARD_OFFSET_Y);
        }
    }

    /*=*************************************************************************
     *                                                                         *
     * Private Implementation                                                  *
     *                                                                         *
     ************************************************************************=*/

    /** The first letters of the name's first and last words, in capitals; of its only word when it has one. */
    private static String initials(String name) {
        List<String> letters = Arrays.stream(name.split("\\s+"))
                .filter(word -> !word.isEmpty() && Character.isLetterOrDigit(word.codePointAt(0)))
                .map(word -> Character.toString(word.codePointAt(0)).toUpperCase())
                .toList();
        return switch (letters.size()) {
            case 0 -> "";
            case 1 -> letters.getFirst();
            default -> letters.getFirst() + letters.getLast();
        };
    }

    /*=*************************************************************************
     *                                                                         *
     * Properties                                                              *
     *                                                                         *
     ************************************************************************=*/

    // -- author name
    /**
     * The name of the author who is signed in.
     */
    private final StringProperty authorName = new SimpleStringProperty(this, "authorName", "");
    public StringProperty authorNameProperty() { return authorName; }
    public String getAuthorName() { return authorName.get(); }
    public void setAuthorName(String value) { authorName.set(value); }
}
