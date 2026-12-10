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
package dev.ikm.komet.kview.mvvm.view.changes.test;

import dev.ikm.komet.kview.mvvm.view.changes.LatestRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The order the unpublished-changes tray shows its refreshes in: the answer to a request is shown
 * unless the answer to a later request already has been.
 */
class LatestRequestTest {

    @Test
    @DisplayName("Answers that come back in the order they were asked for are all shown")
    void answersInOrderAreAllShown() {
        LatestRequest requests = new LatestRequest();
        long first = requests.next();
        long second = requests.next();

        assertTrue(requests.accept(first));
        assertTrue(requests.accept(second));
    }

    @Test
    @DisplayName("An answer that comes back after a later one's is dropped")
    void anAnswerAfterALaterOnesIsDropped() {
        LatestRequest requests = new LatestRequest();
        long first = requests.next();
        long second = requests.next();

        assertTrue(requests.accept(second));
        assertFalse(requests.accept(first), "the first would replace what the second showed");
    }

    @Test
    @DisplayName("The request made last is shown whenever its answer comes back")
    void theRequestMadeLastIsAlwaysShown() {
        LatestRequest requests = new LatestRequest();
        long first = requests.next();
        long second = requests.next();
        long third = requests.next();

        assertTrue(requests.accept(second));
        assertFalse(requests.accept(first));
        assertTrue(requests.accept(third));
    }
}
