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
package dev.ikm.komet.layout.tray;

import dev.ikm.komet.framework.view.ObservableView;
import javafx.beans.value.ObservableIntegerValue;
import javafx.scene.Node;
import javafx.scene.layout.Pane;

/**
 * One journal's copy of a tray a plugin adds to the journal's left sidebar. The journal slides
 * {@link #fxObject()} out when the person selects the tray's toggle.
 *
 * <p>An entry of the sidebar need not have a tray. One whose {@link #fxObject()} is null is a button,
 * which the journal draws as it draws the toggles, and each click on it is given to
 * {@link #clicked(Node)}: for what the person is to see in a window of the journal.
 */
public interface KlSidebarTray {

    /** @return the tray's content, at the width it wants, or null for an entry that has no tray */
    Pane fxObject();

    /**
     * Called at each click on the button of an entry that has no tray. An entry with a tray is told
     * by {@link #shown()} instead.
     *
     * @param button the button, in the scene of the journal it was clicked in
     */
    default void clicked(Node button) {
    }

    /**
     * A count the journal draws on the tray's toggle, or on the button of an entry without one, while it is above zero, as the Trash shows
     * how many items are in it: what is waiting in the tray to be looked at.
     *
     * @return the count, or null for a tray that has none
     */
    default ObservableIntegerValue badge() {
        return null;
    }

    /**
     * Gives the tray the journal's view, once, as the journal adds it: what a gesture in the tray is done
     * by, and where, when it has no card of its own to say so.
     *
     * @param view the journal's view, whose edit coordinate names the person signed in
     */
    default void view(ObservableView view) {
    }

    /** Called as the tray slides out, so a look at it starts from a fresh read. */
    default void shown() {
    }

    /** Called when the journal closes. */
    default void shutdown() {
    }
}
