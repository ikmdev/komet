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

import dev.ikm.komet.layout.storage.KlFileImportProvider;
import dev.ikm.tinkar.coordinate.edit.EditCoordinate;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A kind of file made for the tests of the Import Dataset dialog: a file whose name ends in
 * {@value #ENDING}. It writes nothing, and keeps which file each import was given and which author
 * it was to write as. The dialog finds it as it finds a plugin's kind, as a service.
 */
public final class DroppedTrialKind implements KlFileImportProvider {

    /** The file name ending of the kind. */
    public static final String ENDING = ".import-trial";

    /** One import that ran: the file, and the author of the edit coordinate it was given. */
    public record Ran(Path file, long author) { }

    /** The imports that ran, in order. */
    public static final List<Ran> RAN = new CopyOnWriteArrayList<>();

    /** Made by the service loader. */
    public DroppedTrialKind() {
    }

    @Override
    public String kindName() {
        return "Trial files";
    }

    @Override
    public List<String> extensions() {
        return List.of(ENDING);
    }

    @Override
    public boolean reads(Path file) {
        return file.getFileName().toString().endsWith(ENDING);
    }

    @Override
    public Reading read(Path file) {
        return new Reading() {
            @Override
            public Optional<Outcome> refusal() {
                return Optional.empty();
            }

            @Override
            public Optional<Question> question() {
                return Optional.empty();
            }

            @Override
            public Outcome run(ViewCalculator view, EditCoordinate edit) {
                RAN.add(new Ran(file, edit.getAuthorNidForChanges()));
                return new Outcome(true, "Imported " + file.getFileName() + " in the trial.");
            }
        };
    }
}
