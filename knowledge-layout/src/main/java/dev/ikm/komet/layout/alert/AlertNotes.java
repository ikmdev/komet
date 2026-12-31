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

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The notes at the bottom of a window, the newest lowest. A press goes through them to what is under
 * them, and each goes away once there was time to read it.
 */
final class AlertNotes extends Pane {

    /** The most notes at a time: the oldest makes room. A note worth finding again is on a list. */
    private static final int MOST = 3;
    private static final double MARGIN = 12;
    private static final double MOST_WIDTH = 460;
    private static final Duration FADE = Duration.millis(250);

    private final VBox stack = new VBox(6);
    private final Runnable onEmpty;
    /** The time each note has left. A running animation keeps its note, and so the window, in memory. */
    private final Map<Node, Animation> going = new HashMap<>();

    /** @param onEmpty called when the last note has gone */
    AlertNotes(Runnable onEmpty) {
        this.onEmpty = onEmpty;
        setMouseTransparent(true);
        getStylesheets().add(KlCardAlerts.stylesheet());
        getChildren().add(stack);
    }

    /**
     * Adds a note.
     *
     * @param kind what it tells of
     * @param text what it says
     */
    void add(KlCardAlerts.Note kind, String text) {
        Label note = new Label(text);
        note.getStyleClass().setAll("card-alert-note", kind.styleClass());
        note.setWrapText(true);
        note.setMinHeight(USE_PREF_SIZE);
        stack.getChildren().add(note);
        if (stack.getChildren().size() > MOST) {
            remove(stack.getChildren().getFirst());
        }
        PauseTransition rest = new PauseTransition(timeToRead(text));
        FadeTransition fade = new FadeTransition(FADE, note);
        fade.setToValue(0);
        SequentialTransition away = new SequentialTransition(rest, fade);
        away.setOnFinished(event -> remove(note));
        going.put(note, away);
        away.play();
    }

    /** Four seconds, and more for a longer text: about the pace of slow reading, with an end. */
    static Duration timeToRead(String text) {
        return Duration.millis(Math.clamp(4_000 + 60L * text.length(), 4_000, 15_000));
    }

    /** Takes every note away at once, as when the window closes. */
    void clear() {
        List.copyOf(stack.getChildren()).forEach(this::remove);
    }

    private void remove(Node note) {
        Animation away = going.remove(note);
        if (away != null) {
            away.stop();
        }
        if (stack.getChildren().remove(note) && stack.getChildren().isEmpty()) {
            onEmpty.run();
        }
    }

    @Override
    protected void layoutChildren() {
        double width = Math.min(Math.min(MOST_WIDTH, stack.prefWidth(-1)), Math.max(0, getWidth() - 2 * MARGIN));
        double height = stack.prefHeight(width);
        stack.resizeRelocate(snapPositionX((getWidth() - width) / 2), snapPositionY(getHeight() - MARGIN - height),
                snapSizeX(width), snapSizeY(height));
    }
}
