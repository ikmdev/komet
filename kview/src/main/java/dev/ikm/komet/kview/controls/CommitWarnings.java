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

import dev.ikm.tinkar.common.alert.AlertCategory;
import dev.ikm.tinkar.common.alert.AlertObject;
import javafx.scene.Node;

/**
 * Shows, over a journal, the warnings that a commit was not saved, and that the service is back.
 *
 * <p>They have a toast of their own, above the journal's, so that the message of a next edit does not
 * replace a warning not read yet.
 */
public final class CommitWarnings {

    /** Longer than a toast's ten seconds, since the user stands to lose the change. */
    private static final int SHOWN_MILLIS = 30_000;
    private static final double ABOVE_THE_JOURNALS_TOAST = 56;

    private CommitWarnings() {
    }

    /**
     * Makes the toast for a journal's warnings.
     *
     * @param parent the node the journal's own toast shows over
     * @return the toast
     */
    public static Toast toastOver(Node parent) {
        return new Toast(parent, ABOVE_THE_JOURNALS_TOAST);
    }

    /**
     * Shows an alert if it is about a commit.
     *
     * @param alert the alert
     * @param toast the toast of the journal to show it over; null if none is open
     * @return whether it was shown
     */
    public static boolean show(AlertObject alert, Toast toast) {
        if (alert.getAlertCategory() != AlertCategory.COMMIT || toast == null || !toast.canShow()) {
            return false;
        }
        toast.show(Toast.Status.FAILURE, text(alert), SHOWN_MILLIS);
        return true;
    }

    /**
     * Says that the service is back, in place of a warning still shown that it cannot be reached.
     *
     * @param message what to say
     * @param toast   the toast of the journal to show it over; null if none is open
     */
    public static void showReconnected(String message, Toast toast) {
        if (toast != null && toast.canShow()) {
            toast.show(Toast.Status.SUCCESS, message);
        }
    }

    /** The title and the first paragraph; the rest is for Warnings and Errors. */
    private static String text(AlertObject alert) {
        return alert.getAlertTitle() + ". " + alert.getAlertDescription().split("\n\n", 2)[0];
    }
}
