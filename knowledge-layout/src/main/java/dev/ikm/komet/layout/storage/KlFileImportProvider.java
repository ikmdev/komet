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
package dev.ikm.komet.layout.storage;

import dev.ikm.tinkar.coordinate.edit.EditCoordinate;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * A kind of file that <em>File › Import Dataset…</em> takes in beside a data set and the data that
 * Export wrote, discovered as a service (a {@code provides KlFileImportProvider with …} clause): the
 * plugin that knows the kind reads the file and writes what it has. The first kind is an IKE
 * Document, as one {@code .adoc} file or as the zip of a library of them (decision 7 of
 * {@code plan-2026-12-23-documents-as-an-artifact}, settled by KEC on 2026-12-23).
 *
 * <p>An import has two steps, so that the dialog can ask before anything the knowledge base has is
 * changed: {@link #read} writes nothing and says what importing would do, and
 * {@link Reading#run} does it. Both are called off the JavaFX thread.
 */
public interface KlFileImportProvider {

    /** @return what the provider imports, in a few words for a file chooser's filter, such as {@code IKE Documents} */
    String kindName();

    /**
     * The file name endings of this kind, beside {@code .zip}, which the dialog takes already.
     *
     * @return them, each with its dot, such as {@code .adoc}
     */
    List<String> extensions();

    /**
     * Whether a file is of this kind. It is asked of every file a person chooses, so it reads no more
     * than it needs to tell: a name, or the names of a zip's entries.
     *
     * @param file the file
     * @return whether this provider imports it
     */
    boolean reads(Path file);

    /**
     * Reads a file of this kind and says what importing it would do. Nothing is written.
     *
     * @param file the file
     * @return what was read
     * @throws IOException when the file cannot be read
     */
    Reading read(Path file) throws IOException;

    /** What was read from a file, and the import of it. */
    interface Reading {

        /**
         * @return why nothing of the file can be imported, as an outcome that is not done; empty when
         *         something can
         */
        Optional<Outcome> refusal();

        /**
         * The one question to ask before the import changes something this knowledge base already
         * has.
         *
         * @return the question, or empty when the import changes nothing that is here
         */
        Optional<Question> question();

        /**
         * Imports what was read. Called once, after the person said yes to the {@link #question},
         * when there was one.
         *
         * @param view the view the knowledge base is read under
         * @param edit the edit coordinate of the person
         * @return how it went
         */
        Outcome run(ViewCalculator view, EditCoordinate edit);
    }

    /**
     * A question with a yes and a Cancel.
     *
     * @param header what is asked, one sentence
     * @param detail what a yes does, and what it leaves as it is
     * @param yes    the words on the button that says yes
     */
    record Question(String header, String detail, String yes) { }

    /**
     * How an import went, or why there was none.
     *
     * @param done   whether something was imported, or the knowledge base already had all of it
     * @param brief  the outcome in one short line, shown at the moment the import ends; a line as
     *               long as a full report is wider than the window it is shown in
     * @param report what was done and what was not, in full, which Warnings and Errors keeps
     */
    record Outcome(boolean done, String brief, String report) {

        /**
         * An outcome that one short line tells in full.
         *
         * @param done   whether something was imported
         * @param report the line
         */
        public Outcome(boolean done, String report) {
            this(done, report, report);
        }
    }
}
