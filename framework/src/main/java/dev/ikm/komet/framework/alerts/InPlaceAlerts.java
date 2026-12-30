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
package dev.ikm.komet.framework.alerts;

import dev.ikm.tinkar.common.alert.AlertObject;

import java.util.function.Predicate;

/**
 * Lets a window show an alert its own way, as a journal does with a toast, in place of the dialog.
 */
public final class InPlaceAlerts {

    private static volatile Predicate<AlertObject> presenter = _ -> false;

    private InPlaceAlerts() {
    }

    /**
     * Sets what is offered each alert before a dialog opens for it.
     *
     * @param newPresenter shows the alert and answers true, or answers false to leave it to a dialog;
     *                     called on the JavaFX thread
     */
    public static void setPresenter(Predicate<AlertObject> newPresenter) {
        presenter = newPresenter;
    }

    /**
     * Offers an alert. Call on the JavaFX thread.
     *
     * @param alert the alert
     * @return true if it was shown, so that no dialog is needed
     */
    public static boolean show(AlertObject alert) {
        return presenter.test(alert);
    }
}
