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
package dev.ikm.komet.kleditorapp.factory;

import dev.ikm.komet.framework.observable.ObservableComposer;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.mvvm.view.genpurpose.control.standard.PatternSemanticsStandardPresenter;
import dev.ikm.komet.layout.KlPatternSemanticsFactory;
import dev.ikm.komet.layout.PatternSemanticsPresenter;
import dev.ikm.komet.layout.editor.EditorWindowBaseControl;
import dev.ikm.komet.layout.editor.model.EditorPatternModel;
import dev.ikm.komet.layout.editor.property.KlPropertySet;
import dev.ikm.komet.layout.editor.property.StandardPatternProperties;

import java.util.Optional;
import java.util.UUID;

/**
 * Stands in, for kview's tests, for the factory of the same name in knowledge-layout-editor, which
 * depends on kview and so is not there to be found. It makes the same journal control; there is no
 * editor in kview.
 */
public class KlPatternSemanticsStandardFactory implements KlPatternSemanticsFactory {

    @Override
    public PatternSemanticsPresenter createJournalControl(EditorPatternModel editorPatternModel, ViewProperties viewProperties,
                                                          ObservableComposer composer, UUID journalTopic) {
        return new PatternSemanticsStandardPresenter(editorPatternModel, viewProperties, composer, journalTopic);
    }

    @Override
    public EditorWindowBaseControl createEditorControl(EditorPatternModel editorPatternModel) {
        throw new UnsupportedOperationException("kview has no editor");
    }

    @Override
    public String displayName() {
        return "Standard";
    }

    @Override
    public Optional<KlPropertySet> createProperties() {
        return Optional.of(new StandardPatternProperties());
    }
}
