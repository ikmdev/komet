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
package dev.ikm.komet.layout.help;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Finds the two test books, which this module's tests provide as services
 * ({@code src/test/resources/META-INF/services}) the way plugins provide theirs.
 */
class KlHelpTest {

    @Test
    void theBooksAreEveryProvidersInTheOrderOfTheirTitles() {
        assertEquals(List.of("another test book", "Test book"),
                KlHelp.books().stream().map(KlHelpProvider::title).toList());
    }

    @Test
    void aBookIsFoundByItsIdentifier() {
        assertEquals(Optional.of("Test book"), KlHelp.book("test-book").map(KlHelpProvider::title));
        assertEquals(Optional.empty(), KlHelp.book("no-such-book"));
    }

    @Test
    void helpIsShownWhereTheApplicationSaysAndNowhereBeforeItSays() {
        assertEquals(Optional.empty(), KlHelp.presenter(), "no application has said where help is shown");
        List<String> shown = new java.util.ArrayList<>();
        KlHelp.Presenter windows = (book, topicId) -> shown.add(book.bookId() + "/" + topicId);
        try {
            KlHelp.presenter(windows);
            KlHelp.presenter().orElseThrow().present(KlHelp.book("test-book").orElseThrow(), "second");
            assertEquals(List.of("test-book/second"), shown);
            KlHelp.presenter(null);
            assertEquals(Optional.empty(), KlHelp.presenter());
        } finally {
            KlHelp.presenter(null);
        }
    }
}
