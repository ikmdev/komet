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
package dev.ikm.komet.kview.mvvm.view.changeset.test;

import dev.ikm.komet.kview.mvvm.view.changeset.ImportController;
import dev.ikm.komet.layout.storage.KlFileImportProvider;
import dev.ikm.tinkar.coordinate.edit.EditCoordinate;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import one.jpro.platform.file.ExtensionFilter;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The files the Import Dataset dialog offers: a zip as before, and each kind of file that a plugin
 * reads, such as one IKE Document.
 */
class ImportFileFiltersTest {

    private static final ExtensionFilter ZIP = ExtensionFilter.of("Zip Files", ".zip");

    @Test
    void withNoKindFromAPluginTheDialogOffersWhatItDidBefore() {
        assertEquals(ZIP, ImportController.droppedFilter(List.of()));
        assertEquals(List.of(ZIP, ExtensionFilter.ANY), ImportController.browsedFilters(List.of()));
    }

    @Test
    void eachKindAPluginReadsCanBeDroppedAndIsOfferedByItsName() {
        List<KlFileImportProvider> kinds = List.of(kind("IKE Documents", ".adoc"), kind("Trial files", ".trial", ".adoc"),
                kind("Zips of a kind", ".zip"), kind("Recognized by what is in them"));

        assertEquals(new ExtensionFilter("Data sets and documents", List.of(".zip", ".adoc", ".trial")), ImportController.droppedFilter(kinds),
                "each ending once, a zip first");
        assertEquals(List.of(ZIP, new ExtensionFilter("IKE Documents", List.of(".adoc")),
                        new ExtensionFilter("Trial files", List.of(".trial", ".adoc")),
                        new ExtensionFilter("Zips of a kind", List.of(".zip")), ExtensionFilter.ANY),
                ImportController.browsedFilters(kinds), "zip files first, a kind with no ending of its own is not listed, any file last");
    }

    private static KlFileImportProvider kind(String name, String... endings) {
        return new Trial(name, List.of(endings), Optional.empty(), Optional.empty(), new KlFileImportProvider.Outcome(true, "done"));
    }

    /** A kind of file made for the test: it reads any file, and keeps how often its import ran. */
    private static final class Trial implements KlFileImportProvider {
        private final String kind;
        private final List<String> endings;
        private final Optional<Outcome> refusal;
        private final Optional<Question> question;
        private final Outcome outcome;
        private final AtomicInteger ran = new AtomicInteger();

        Trial(String kind, List<String> endings, Optional<Outcome> refusal, Optional<Question> question, Outcome outcome) {
            this.kind = kind;
            this.endings = endings;
            this.refusal = refusal;
            this.question = question;
            this.outcome = outcome;
        }

        @Override
        public String kindName() {
            return kind;
        }

        @Override
        public List<String> extensions() {
            return endings;
        }

        @Override
        public boolean reads(Path file) {
            return true;
        }

        @Override
        public Reading read(Path file) {
            return new Reading() {
                @Override
                public Optional<Outcome> refusal() {
                    return refusal;
                }

                @Override
                public Optional<Question> question() {
                    return question;
                }

                @Override
                public Outcome run(ViewCalculator view, EditCoordinate edit) {
                    ran.incrementAndGet();
                    return outcome;
                }
            };
        }
    }
}
