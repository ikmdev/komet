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

import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;

/**
 * The mark of a window that waits for an answer, for whatever lists the windows of a journal: a round
 * question mark. It is there only while there is a question.
 */
public final class KlQuestionMark extends Label {

    private final ReadOnlyStringWrapper question = new ReadOnlyStringWrapper(this, "question");

    /** Builds a mark that is not shown yet. */
    public KlQuestionMark() {
        super("?");
        getStyleClass().setAll("card-question-mark");
        getStylesheets().add(KlCardAlerts.stylesheet());
        setMinSize(USE_PREF_SIZE, USE_PREF_SIZE);
        setQuestion(null);
    }

    /**
     * Shows the mark, or takes it away.
     *
     * @param words what waits for an answer, shown when the pointer rests on the mark; null when nothing
     *              does
     */
    public void setQuestion(String words) {
        question.set(words);
        setVisible(words != null);
        setManaged(words != null);
        setAccessibleText(words);
        setTooltip(words == null ? null : new Tooltip(words));
    }

    /** @return the words given to {@link #setQuestion} */
    public String getQuestion() {
        return question.get();
    }

    /** @return the words given to {@link #setQuestion}, to follow */
    public ReadOnlyStringProperty questionProperty() {
        return question.getReadOnlyProperty();
    }
}
