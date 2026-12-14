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

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Reads the test book in {@code src/test/resources/META-INF/komet-help/test-book}: its contents
 * from {@code nav.adoc} and its topics' sources.
 */
class KlResourceHelpProviderTest {

    /** The test book, read from this module's resources like a plugin's. */
    private static final class TestBook extends KlResourceHelpProvider {
        TestBook() {
            super("test-book", "Test book");
        }
    }

    private final TestBook book = new TestBook();

    @Test
    void contentsFollowTheNavigationFileInOrderAndDepth() {
        assertEquals(List.of(
                        new KlHelpProvider.Entry("first", "The first topic", 1),
                        new KlHelpProvider.Entry("second", "The second topic", 2),
                        new KlHelpProvider.Entry("missing", "Missing title", 1)),
                book.contents());
    }

    @Test
    void anEntryWithoutTextTakesItsTopicsTitle() {
        assertEquals("The second topic", book.contents().get(1).title());
    }

    @Test
    void aTopicsSourceIsItsAsciiDoc() {
        assertTrue(book.source("first").orElseThrow().contains("xref:second.adoc[the second]"));
        assertEquals(Optional.empty(), book.source("missing"));
    }

    @Test
    void aPictureOfTheBookIsReadByItsPathWithinTheBook() throws IOException {
        URL picture = book.resource("images/two-dots.png").orElseThrow();
        try (InputStream in = picture.openStream()) {
            byte[] bytes = in.readAllBytes();
            assertEquals("PNG", new String(bytes, 1, 3, StandardCharsets.US_ASCII), "the picture's own bytes");
        }
        assertEquals(Optional.empty(), book.resource("images/no-such.png"));
    }

    @Test
    void onlyAPathWithinTheBookIsRead() {
        for (String outside : List.of("", "/META-INF/komet-help/test-book/images/two-dots.png", "../test-book/images/two-dots.png",
                "images/../../test-book/images/two-dots.png", "jar:images/two-dots.png", "images\\two-dots.png")) {
            assertEquals(Optional.empty(), book.resource(outside), outside);
        }
    }

    @Test
    void theConventionalRootIsUnderMetaInf() {
        assertEquals("META-INF/komet-help/test-book/", KlResourceHelpProvider.defaultRoot("test-book"));
        assertEquals(Optional.of("Title"), KlResourceHelpProvider.documentTitle(":toc:\n= Title\n\nText"));
        assertEquals(Optional.empty(), KlResourceHelpProvider.documentTitle("== Section only"));
    }

    @Test
    void aTopicsSummaryIsItsDescription() {
        assertEquals(Optional.of("Says what a card is for."), KlResourceHelpProvider.documentSummary("""
                = Title
                :description: Says what a card is *for*.

                The first line of the first paragraph.
                """));
    }

    @Test
    void withoutADescriptionATopicsSummaryIsTheFirstLineOfItsFirstParagraph() {
        assertEquals(Optional.of("See the second."), book.summary("first"));
        assertEquals(Optional.of("The card reads documents from git."), KlResourceHelpProvider.documentSummary("""
                = Opening a document
                :toc:
                // a comment

                [NOTE]
                ----
                Not this.
                ----
                .A block title
                The card reads documents from git.
                It reads folders without git too.
                """));
        assertEquals(Optional.empty(), book.summary("missing"));
        assertEquals(Optional.empty(), KlResourceHelpProvider.documentSummary("= Title only\n\n== A section\n"));
    }

    @Test
    void aLongSummaryIsCutAtAWord() {
        String summary = KlResourceHelpProvider.documentSummary("= T\n\n" + "word ".repeat(80)).orElseThrow();
        assertTrue(summary.length() <= KlResourceHelpProvider.SUMMARY_LENGTH, summary);
        assertTrue(summary.endsWith("word…"), summary);
    }
}
