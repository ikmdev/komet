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
package dev.ikm.komet.kview.mvvm.view.changes;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Keeps what a view shows in the order it was asked for, when each answer is worked out on a thread
 * of a shared pool. Two answers can come back in the other order, and the older one, coming back
 * last, would replace the newer: the unpublished-changes tray then listed one change when two had
 * been saved one straight after the other, and stayed that way until the next change.
 *
 * <p>{@link #next()} numbers a request as it is made. {@link #accept} says whether its answer may
 * be shown, which it may be until the answer to a later request has been. The request made last is
 * therefore always shown, and it is worked out after everything that led to it.
 */
public final class LatestRequest {

    private final AtomicLong made = new AtomicLong();

    /** The number of the latest request whose answer was accepted; guarded by this. */
    private long accepted;

    /**
     * Numbers a new request. Call it where the request is made, before its answer is worked out.
     *
     * @return the request's number, to give to {@link #accept} with its answer
     */
    public long next() {
        return made.incrementAndGet();
    }

    /**
     * Whether the answer to a request may be shown: it may unless the answer to a later request
     * already has been. An answer accepted here is taken as shown.
     *
     * @param request the request's number, from {@link #next()}
     * @return true to show the answer; false to drop it, a later one being shown already
     */
    public synchronized boolean accept(long request) {
        if (request < accepted) {
            return false;
        }
        accepted = request;
        return true;
    }
}
