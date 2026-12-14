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

import dev.ikm.tinkar.common.service.PluggableService;
import javafx.scene.control.TextArea;
import javafx.scene.layout.Region;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Finds help: the book a {@link KlHelpProvider} answers for, and the viewer a
 * {@link KlHelpViewer.Factory} makes, both discovered as services through
 * {@link PluggableService}, so plugins in their own layers are found too.
 */
public final class KlHelp {

    /**
     * The identifier of <em>Using Komet</em>, the book of the IKE user guide that Komet's desktop provides
     * (released as {@code network.ike.guides:using-komet}, the jar with the {@code komet-help} classifier).
     * Every help topic is written there, so a card names its topic in this book: {@code komet-} and the
     * topic's name.
     */
    public static final String USING_KOMET = "using-komet";

    /**
     * What shows the person a topic of a book where they read help: the application gives one as it starts,
     * Komet's desktop its help windows, so a plugin such as the Komet Assistant can open a topic without knowing
     * which windows the application has.
     */
    @FunctionalInterface
    public interface Presenter {

        /**
         * Shows a topic, bringing its book's help to the front. Called on the JavaFX thread.
         *
         * @param book    the book
         * @param topicId the topic's identifier within the book, which the book has
         */
        void present(KlHelpProvider book, String topicId);
    }

    private static volatile Presenter presenter;

    private KlHelp() {
    }

    /**
     * Gives what shows help. The application calls this once, as it starts; a later call replaces it.
     *
     * @param shows what shows a topic, or {@code null} for nothing
     */
    public static void presenter(Presenter shows) {
        presenter = shows;
    }

    /**
     * What shows help, as the application gave it.
     *
     * @return it, or empty where the application shows help nowhere, as in a test
     */
    public static Optional<Presenter> presenter() {
        return Optional.ofNullable(presenter);
    }

    /**
     * Every book a plugin provides, in the order of their titles, as a list of the application's help
     * shows them: the Help menu has a command for each.
     *
     * @return the books; empty when no plugin provides help
     */
    public static List<KlHelpProvider> books() {
        List<KlHelpProvider> books = new ArrayList<>();
        for (KlHelpProvider provider : PluggableService.load(KlHelpProvider.class)) {
            books.add(provider);
        }
        books.sort(Comparator.comparing(KlHelpProvider::title, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(KlHelpProvider::bookId));
        return books;
    }

    /**
     * The book with the given identifier.
     *
     * @param bookId the book's identifier
     * @return the book, or empty when no provider answers for it
     */
    public static Optional<KlHelpProvider> book(String bookId) {
        for (KlHelpProvider provider : PluggableService.load(KlHelpProvider.class)) {
            if (provider.bookId().equals(bookId)) {
                return Optional.of(provider);
            }
        }
        return Optional.empty();
    }

    /**
     * A viewer for a book: the first viewer service's, or one that shows a topic's source as text
     * when no plugin provides a viewer.
     *
     * @param book the book
     * @return the viewer
     */
    public static KlHelpViewer viewer(KlHelpProvider book) {
        return PluggableService.load(KlHelpViewer.Factory.class).findFirst()
                .map(factory -> factory.create(book))
                .orElseGet(() -> new SourceViewer(book));
    }

    /** The fallback viewer: a topic's AsciiDoc source, selectable, in a read-only text area. */
    private static final class SourceViewer implements KlHelpViewer {
        private final KlHelpProvider book;
        private final TextArea text = new TextArea();

        SourceViewer(KlHelpProvider book) {
            this.book = book;
            text.setEditable(false);
            text.setWrapText(true);
        }

        @Override
        public Region fxObject() {
            return text;
        }

        @Override
        public void show(String topicId) {
            text.setText(book.source(topicId).orElse("The book " + book.title() + " has no topic " + topicId + "."));
        }
    }
}
