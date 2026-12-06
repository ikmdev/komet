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
package dev.ikm.komet.kview.mvvm.view.journal;

import java.util.UUID;

/**
 * One window of a journal, as the {@link JournalWindowsPanel} lists it.
 *
 * @param id          the window's topic, which tells it apart from the journal's other windows
 * @param title       what the window shows: the component's name, or the card's title
 * @param kind        the kind of window in words ("Concept", "Pattern", a KL editor layout's title)
 * @param glyph       which miniature window is drawn in front of the title
 * @param inView      whether any of the window is in the part of the journal on screen
 * @param focused     whether it is the window the person is working in
 * @param creating    whether the window is still creating its component
 * @param unpublished whether the window's component has unpublished changes
 */
public record JournalWindowItem(UUID id, String title, String kind, Glyph glyph, boolean inView, boolean focused,
                                boolean creating, boolean unpublished) {

    /**
     * Starts an item for a window, to be completed by name:
     * {@code JournalWindowItem.builder(id).title("Asthma").kind("Concept").glyph(Glyph.CONCEPT).build()}.
     * What is not given is false: the window is out of view, not the one being worked in, not
     * creating its component, and has nothing unpublished.
     *
     * @param id the window's topic
     * @return a builder for the window's item
     */
    public static Builder builder(UUID id) {
        return new Builder(id);
    }

    /** The miniature window drawn in front of a row's title, in the colours of the window's chrome. */
    public enum Glyph {
        /** The blue chrome of a Concept window. */
        CONCEPT("concept"),
        /** The grey chrome of a Pattern window. */
        PATTERN("pattern"),
        /** The teal chrome of a Semantic window. */
        SEMANTIC("semantic"),
        /** The light chrome of a window built in the KL editor. */
        CUSTOM("custom"),
        /** A card or tool window, which has no title tab. */
        CARD("card");

        private final String styleClass;

        Glyph(String styleClass) {
            this.styleClass = styleClass;
        }

        /** @return the style class that gives the glyph its colours */
        public String getStyleClass() {
            return styleClass;
        }
    }

    /** Puts a {@link JournalWindowItem} together one named value at a time; see {@link #builder(UUID)}. */
    public static final class Builder {

        private final UUID id;
        private String title;
        private String kind;
        private Glyph glyph;
        private boolean inView;
        private boolean focused;
        private boolean creating;
        private boolean unpublished;

        private Builder(UUID id) {
            this.id = id;
        }

        /**
         * @param title what the window shows: the component's name, or the card's title
         * @return this builder
         */
        public Builder title(String title) {
            this.title = title;
            return this;
        }

        /**
         * @param kind the kind of window in words ("Concept", "Pattern", a KL editor layout's title)
         * @return this builder
         */
        public Builder kind(String kind) {
            this.kind = kind;
            return this;
        }

        /**
         * @param glyph which miniature window is drawn in front of the title
         * @return this builder
         */
        public Builder glyph(Glyph glyph) {
            this.glyph = glyph;
            return this;
        }

        /**
         * @param inView whether any of the window is in the part of the journal on screen
         * @return this builder
         */
        public Builder inView(boolean inView) {
            this.inView = inView;
            return this;
        }

        /**
         * @param focused whether it is the window the person is working in
         * @return this builder
         */
        public Builder focused(boolean focused) {
            this.focused = focused;
            return this;
        }

        /**
         * @param creating whether the window is still creating its component
         * @return this builder
         */
        public Builder creating(boolean creating) {
            this.creating = creating;
            return this;
        }

        /**
         * @param unpublished whether the window's component has unpublished changes
         * @return this builder
         */
        public Builder unpublished(boolean unpublished) {
            this.unpublished = unpublished;
            return this;
        }

        /** @return the item, with everything given so far */
        public JournalWindowItem build() {
            return new JournalWindowItem(id, title, kind, glyph, inView, focused, creating, unpublished);
        }
    }
}
