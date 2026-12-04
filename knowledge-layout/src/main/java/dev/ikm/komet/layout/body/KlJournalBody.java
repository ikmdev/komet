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
package dev.ikm.komet.layout.body;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.layout.Region;

import java.util.concurrent.CompletableFuture;

/**
 * What a journal shows in place of its canvas of windows: one thing, such as a document, that fills the
 * journal's window. A journal with a body places no windows of its own; whatever would open one opens it
 * in the journal's partner journal. Made by a {@link KlJournalBodyProvider} when the journal opens and kept
 * for the journal's life.
 */
public interface KlJournalBody {

    /** @return the body's node, which the journal lays out over the whole of its working area */
    Region fxObject();

    /**
     * The part of the body under its own bars, where its content is. The journal floats its assistant button
     * over this node's top-right corner, clear of the body's controls.
     *
     * @return the node; by default the whole body
     */
    default Node workingArea() {
        return fxObject();
    }

    /**
     * The concepts and the statements the body names, in the order it first names them, kept current as
     * the body changes. The journal's partner lists them, so a person can work through them there while the
     * body stays in view.
     *
     * @return what the body names; nothing by default
     */
    default ObservableList<KlNamedConcept> namedConcepts() {
        return FXCollections.emptyObservableList();
    }

    /**
     * Shows where the body names something: brings that place into view and marks it. Asked again for
     * the same thing, it goes on to the next place the body names it, and round to the first.
     *
     * @param named one of {@link #namedConcepts()}
     * @return whether a place was shown; false by default, and when the body cannot find the name
     */
    default boolean show(KlNamedConcept named) {
        return false;
    }

    /**
     * Whether the body can write a concept it names into the knowledge base: one the knowledge base does
     * not have, whose identity the body derives from the concept's name. A concept the body names by an
     * identifier alone is another knowledge base's to supply, and the body cannot write it.
     *
     * @param concept one of {@link #namedConcepts()}
     * @return whether {@link #create} would write it; false by default
     */
    default boolean canCreate(KlNamedConcept concept) {
        return false;
    }

    /**
     * Writes a concept the body names into the knowledge base, uncommitted, the way the body's own blocks
     * write the concepts they name: under the identity its name derives, with its name, and with a stated
     * definition that says only that it is a concept, for the person to replace. It is the person's to
     * publish or discard with their other changes.
     *
     * @param concept one of {@link #namedConcepts()} for which {@link #canCreate} answers true
     * @return completes with a sentence for the person once the concept is written, and exceptionally,
     *         with the reason as its message, when it is not
     */
    default CompletableFuture<String> create(KlNamedConcept concept) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("This journal's body writes no concepts."));
    }

    /** The journal is saving its state, as it does when Komet quits: save what the body keeps. */
    default void save() {
    }

    /** The journal is closing: save what the body keeps and let go of what outlives it. */
    default void shutdown() {
    }
}
