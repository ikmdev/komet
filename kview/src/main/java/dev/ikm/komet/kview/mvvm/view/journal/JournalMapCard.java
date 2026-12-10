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

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.util.Duration;

/**
 * The journal's {@link JournalMap map} as a card that lies over the journal itself, for a corner of
 * it. The map is a tool for moving around the journal, so the card keeps quiet until it is reached
 * for: at rest it is faded and nearly colourless; under the pointer, and for as long as it is
 * pressed, it is drawn in full, with a button at its corner that asks for the map to be taken off the
 * journal.
 * <p>
 * The card knows nothing of the journal. Its {@link #getMap() map} is given what to draw and reports
 * what the person asks for, as the map of the Windows panel does.
 */
public class JournalMapCard extends StackPane {

    /** How long the card takes to come forward, and to fall back. */
    private static final Duration WAKE_DURATION = Duration.millis(150);
    /** How much of the card shows at rest. */
    private static final double REST_OPACITY = 0.6;
    /** How far the card's colours are drained at rest: -1 would leave only greys. */
    private static final double REST_SATURATION = -0.75;
    /** The colour of the shadow that lifts the card while it is reached for. */
    private static final Color AWAKE_SHADOW = Color.rgb(33, 36, 48, 0.2);

    private final JournalMap map = new JournalMap();
    private final ColorAdjust colour = new ColorAdjust();
    private final DropShadow shadow = new DropShadow();
    private final Timeline waking = new Timeline();
    /** How far forward the card is: 0 at rest, 1 when reached for. */
    private final DoubleProperty presence = new SimpleDoubleProperty(this, "presence", 0);
    /** Whether the card is reached for. Held here, as what it is computed from does not hold it. */
    private final BooleanBinding reachedFor = hoverProperty().or(pressedProperty());

    /*=*************************************************************************
     *                                                                         *
     * Constructors                                                            *
     *                                                                         *
     ************************************************************************=*/

    /** Builds a card with an empty map. */
    public JournalMapCard() {
        getStyleClass().add("journal-map-card");
        // No larger than its map asks for, so the journal around it stays the journal's.
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        // Its plate alone takes the pointer: not the room its shadow and its button stand in around it.
        setPickOnBounds(false);

        Region closeIcon = new Region();
        closeIcon.getStyleClass().addAll("icon", "windows-close-icon");
        Button close = new Button();
        close.getStyleClass().add("map-card-close");
        close.setId("journalMapCardClose");
        close.setGraphic(closeIcon);
        close.setFocusTraversable(false);
        close.setTooltip(new Tooltip("Hide the map"));
        close.setOnAction(actionEvent -> {
            if (getOnDismiss() != null) {
                getOnDismiss().run();
            }
        });
        // The button comes and goes with the card: there to be pressed only once the card is reached for.
        close.opacityProperty().bind(presence);
        // Half of it stands outside the card. Unseen, it takes no press meant for the journal under it.
        close.mouseTransparentProperty().bind(presence.lessThan(0.5));
        StackPane.setAlignment(close, Pos.TOP_RIGHT);
        getChildren().addAll(map, close);

        shadow.setRadius(14);
        shadow.setOffsetY(4);
        shadow.setInput(colour);
        setEffect(shadow);
        presence.subscribe(this::showPresence);
        reachedFor.subscribe(this::wake);
    }

    /*=*************************************************************************
     *                                                                         *
     * Public API                                                              *
     *                                                                         *
     ************************************************************************=*/

    /**
     * The map the card shows.
     *
     * @return the card's map, to be given the journal's windows, size and part on screen
     */
    public JournalMap getMap() {
        return map;
    }

    /*=*************************************************************************
     *                                                                         *
     * Private Implementation                                                  *
     *                                                                         *
     ************************************************************************=*/

    /** Brings the card forward, or lets it fall back. */
    private void wake(boolean reachedFor) {
        waking.stop();
        waking.getKeyFrames().setAll(new KeyFrame(WAKE_DURATION, new KeyValue(presence, reachedFor ? 1 : 0)));
        waking.play();
    }

    private void showPresence(Number value) {
        double forward = value.doubleValue();
        setOpacity(REST_OPACITY + (1 - REST_OPACITY) * forward);
        colour.setSaturation(REST_SATURATION * (1 - forward));
        shadow.setColor(AWAKE_SHADOW.deriveColor(0, 1, 1, forward));
    }

    /*=*************************************************************************
     *                                                                         *
     * Properties                                                              *
     *                                                                         *
     ************************************************************************=*/

    // -- on dismiss
    /** Called when the card's button is pressed: take the map off the journal. */
    private final ObjectProperty<Runnable> onDismiss = new SimpleObjectProperty<>(this, "onDismiss");
    public ObjectProperty<Runnable> onDismissProperty() { return onDismiss; }
    public Runnable getOnDismiss() { return onDismiss.get(); }
    public void setOnDismiss(Runnable value) { onDismiss.set(value); }
}
