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
package dev.ikm.komet.kview.controls;

import javafx.beans.binding.Bindings;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.scene.control.Label;

/**
 * The count on a sidebar toggle's icon: how many things are in the toggle's tray. It is shown while
 * the count is above zero.
 * <p>
 * The badge is as wide as its text at any text size, whatever width its parent has. A toggle's
 * graphic is fixed at the width of its icon so that a count does not move the icon, and a label
 * given less width than its text needs draws an ellipsis in place of the text: on the 14px toggle
 * the badge's text is 10.5px, two digits need a little more than the 12px a 20px graphic leaves
 * inside the badge's padding, and every count from 10 up was drawn as "…".
 * <p>
 * A count above {@value #MOST_SHOWN} reads "{@value #MOST_SHOWN}+", so the badge stays a small pill
 * at the corner of its icon; the tray says the count in full.
 */
public class CountBadge extends Label {

    /** The largest count shown as itself. */
    public static final int MOST_SHOWN = 99;

    private static final String STYLE_CLASS = "change-count-badge";

    private final IntegerProperty count = new SimpleIntegerProperty(this, "count");

    /** A badge with a count of zero, so not shown yet. */
    public CountBadge() {
        getStyleClass().add(STYLE_CLASS);
        setMinWidth(USE_PREF_SIZE);
        textProperty().bind(Bindings.createStringBinding(() -> text(count.get()), count));
        visibleProperty().bind(count.greaterThan(0));
    }

    /**
     * @param count a count
     * @return what the badge reads for it
     */
    public static String text(int count) {
        return count > MOST_SHOWN ? MOST_SHOWN + "+" : Integer.toString(count);
    }

    /** @return the count; the badge is shown while it is above zero */
    public IntegerProperty countProperty() {
        return count;
    }

    /** @return the count */
    public int getCount() {
        return count.get();
    }

    /** @param count the count */
    public void setCount(int count) {
        this.count.set(count);
    }
}
