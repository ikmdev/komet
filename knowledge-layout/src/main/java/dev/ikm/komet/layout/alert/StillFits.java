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
package dev.ikm.komet.layout.alert;

import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Whether a question still fits what it was asked about. It is asked again when the answer comes,
 * since a question over one window leaves the rest of Komet at work: another window, the assistant or a
 * colleague's sync can change what the question is about before it is answered.
 *
 * <p>An answer to a question that no longer fits does nothing. The window says so, with the reason
 * given here.</p>
 */
@FunctionalInterface
public interface StillFits {

    /** For a question whose answer depends on nothing that other work can change. */
    StillFits ALWAYS = Optional::empty;

    /**
     * Checks the question against how things are now. Called on the JavaFX thread, so it must be quick.
     *
     * @return why the question no longer fits, as a sentence a person reads ("The document has changed
     * since."), or empty when it still fits
     */
    Optional<String> whyNot();

    /**
     * A question that fits for as long as something stays as it is now.
     *
     * @param state  reads what must not change, such as the version of a document or the number of its
     *               edits; it is read now and again when the answer comes, and the two are compared with
     *               {@code equals}
     * @param whyNot what to tell the person when it has changed
     * @return the check
     */
    static StillFits unchanged(Supplier<?> state, String whyNot) {
        Objects.requireNonNull(whyNot, "whyNot is null");
        Object asked = state.get();
        return () -> Objects.equals(asked, state.get()) ? Optional.empty() : Optional.of(whyNot);
    }

    /**
     * A question that fits while a condition is true.
     *
     * @param condition the condition, read when the answer comes
     * @param whyNot    what to tell the person when it is false
     * @return the check
     */
    static StillFits when(BooleanSupplier condition, String whyNot) {
        Objects.requireNonNull(condition, "condition is null");
        Objects.requireNonNull(whyNot, "whyNot is null");
        return () -> condition.getAsBoolean() ? Optional.empty() : Optional.of(whyNot);
    }

    /**
     * Both this check and another.
     *
     * @param other the other check, made when this one finds nothing
     * @return a check with the first reason found
     */
    default StillFits and(StillFits other) {
        Objects.requireNonNull(other, "other is null");
        return () -> whyNot().or(other::whyNot);
    }
}
