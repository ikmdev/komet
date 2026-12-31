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

import dev.ikm.tinkar.common.alert.AlertObject;
import dev.ikm.tinkar.common.alert.AlertStreams;
import dev.ikm.tinkar.common.alert.AlertType;
import dev.ikm.tinkar.common.id.PublicIdStringKey;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.common.util.broadcast.Broadcaster;
import dev.ikm.tinkar.common.util.broadcast.Subscriber;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Follows the commits of one edit, so that Komet says it was published only if the server saved it.
 *
 * <p>Start one before committing, and {@link #show} the message after. Connected to a server, a commit
 * sends its outcome on the committing thread before it returns (komet-grpc-plugin's
 * {@code CommitOutcomes}, which holds the same stream id). On a local knowledge base no outcome is
 * sent, and the message is shown as it is.
 */
public final class CommitCheck {

    /** The stream outcomes come on: not saved is a warning, kept in Komet is information, saved is success. */
    public static final PublicIdStringKey<Broadcaster<AlertObject>> STREAM = new PublicIdStringKey<>(
            PublicIds.of("6c0e4f0e-5d0b-4b53-9b8e-2f4b7f0f7a51"), "commit outcomes");

    private static final ThreadLocal<CommitCheck> CURRENT = new ThreadLocal<>();
    /** Held here because the stream holds its subscribers weakly. */
    private static final Subscriber<AlertObject> OUTCOMES = outcome -> {
        CommitCheck check = CURRENT.get();
        if (check != null) {
            check.outcomes.add(outcome.getAlertType());
        }
    };

    static {
        AlertStreams.get(STREAM).addSubscriberWithWeakReference(OUTCOMES);
    }

    private final Set<AlertType> outcomes = ConcurrentHashMap.newKeySet();

    /**
     * Starts following the commits this thread makes from now on, until another check is started on it.
     *
     * @return the check
     */
    public static CommitCheck start() {
        CommitCheck check = new CommitCheck();
        check.follow();
        return check;
    }

    /** Follows the commits of the calling thread, for a commit made on another thread than the check. */
    public void follow() {
        CURRENT.set(this);
    }

    /** Whether any of the edit was not saved, of which the user is told by a warning. */
    public boolean failed() {
        return outcomes.contains(AlertType.WARNING);
    }

    /**
     * Shows the message if the edit was saved. If it was not, nothing is shown: the warning that it was
     * not saved says so. If it was kept from the server, in all or in part, that is said instead.
     *
     * @param toast   where to show it
     * @param message what to say of an edit that was saved
     */
    public void show(Toast toast, String message) {
        if (failed()) {
            return;
        }
        if (outcomes.contains(AlertType.INFORMATION)) {
            message = outcomes.contains(AlertType.SUCCESS) ? ServiceMessages.PARTLY_KEPT : ServiceMessages.KEPT;
        }
        toast.show(Toast.Status.SUCCESS, message);
    }
}
