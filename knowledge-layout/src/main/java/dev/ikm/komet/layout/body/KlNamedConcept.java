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

import dev.ikm.tinkar.common.id.PublicId;

/**
 * Something a journal's {@linkplain KlJournalBody body} names, as the body's partner journal lists it: a
 * concept, a statement, or a candidate. A statement is named the way a concept is, by a sentence, and is
 * not a concept: it is something stated with a value, as a finding or a parameter of a decision is, and it
 * is listed apart from the concepts, with its value. A candidate is words standing where a concept is
 * needed and none is chosen yet.
 *
 * <p>The public id is the one the body's text gives or derives, which the knowledge base may or may not
 * have a component for yet: whether it does is asked of the knowledge base when the thing is listed, not
 * kept here.
 *
 * @param kind     whether it is a concept or a statement
 * @param publicId the public id the body's text gives it, or derives from its name
 * @param name     the name the body calls it by
 * @param value    a statement's value in words, as "0.83 to 0.95"; a candidate's place and standing, as
 *                 "topic, pending"; empty for a concept, and for a statement whose value the body does
 *                 not give
 * @param mentions how many times the body names it, at least 1
 */
public record KlNamedConcept(Kind kind, PublicId publicId, String name, String value, int mentions) {

    /** What a name names. */
    public enum Kind {
        /** A concept. */
        CONCEPT,
        /** Something stated with a value, named by a sentence. */
        STATEMENT,
        /**
         * A candidate: words a statement uses where it needs a concept and has none yet, awaiting a
         * person's decision whether an existing concept is meant or a new one is needed.
         */
        CANDIDATE
    }

    /**
     * A concept.
     *
     * @param publicId the public id the body's text gives it, or derives from its name
     * @param name     the name the body calls it by
     * @param mentions how many times the body names it
     */
    public KlNamedConcept(PublicId publicId, String name, int mentions) {
        this(Kind.CONCEPT, publicId, name, "", mentions);
    }
}
