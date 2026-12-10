package dev.ikm.komet.kview.klauthoring.editable.ditreefield;

import dev.ikm.komet.framework.observable.ObservableField;
import dev.ikm.komet.framework.observable.ObservableStamp;
import dev.ikm.komet.framework.view.ObservableView;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.klauthoring.readonly.ditreefield.KlReadOnlyDiTreeField;
import dev.ikm.komet.kview.klfields.KlDiTreeEditorFieldFactory;
import dev.ikm.komet.layout.InlineEditSaver;
import dev.ikm.komet.layout.version.field.KlDirectedTreeField;
import dev.ikm.komet.layout.version.field.KlField;
import dev.ikm.komet.layout.version.field.KlFieldFactory;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.graph.DiTreeEntity;

/**
 * A factory class for creating instances of {@link KlStatedAxiomDiTreeField} — the inline-editing
 * axiom tree used in the window body for stated logical definitions.
 */
public class KlStatedAxiomDiTreeFieldFactory implements KlFieldFactory<DiTreeEntity>, KlDiTreeEditorFieldFactory {

    /**
     * The axiom tree edits the stated definition alone: the pattern the view's logic coordinate
     * names for stated axioms.
     * @param patternNid The pattern of the semantic whose tree field is shown
     * @param viewCalculator The view the field is shown under
     * @return true for the view's stated axioms pattern
     */
    @Override
    public boolean editsPattern(long patternNid, ViewCalculator viewCalculator) {
        return patternNid == viewCalculator.viewCoordinateRecord().logicCoordinate().statedAxiomsPatternNid();
    }

    /**
     * Creates an instance of KlStatedAxiomDiTreeField.
     * @param observableField The observable field containing the stated DiTreeEntity logical definition
     * @param observableView The observable view context
     * @param stamp4field The observable stamp providing versioning information
     * @return An instance of KlField&lt;DiTreeEntity&gt; rendering an inline-editing axiom tree
     */
    @Override
    public KlField<DiTreeEntity> create(ObservableField<DiTreeEntity> observableField, ObservableView observableView, ObservableStamp stamp4field) {
        return new KlStatedAxiomDiTreeField(observableField, observableView, stamp4field);
    }

    /**
     * Creates the field with its structure menus sourced from the axiom rules engine, which needs
     * the full {@link ViewProperties} that the {@link KlFieldFactory} contract does not carry —
     * the same extra-parameter precedent as
     * {@code KlReadOnlyComponentSetFieldFactory}.
     * @param observableField The observable field containing the stated DiTreeEntity logical definition
     * @param viewProperties The view the rules engine runs against
     * @param stamp4field The observable stamp providing versioning information
     * @param inlineEditSaver What applied edits are saved uncommitted through, for the host window's Publish action
     *                         to commit; null to commit each applied edit right away
     * @return An instance of KlField&lt;DiTreeEntity&gt; rendering an inline-editing axiom tree
     */
    @Override
    public KlField<DiTreeEntity> create(ObservableField<DiTreeEntity> observableField, ViewProperties viewProperties, ObservableStamp stamp4field, InlineEditSaver inlineEditSaver) {
        return new KlStatedAxiomDiTreeField(observableField, viewProperties, stamp4field, inlineEditSaver);
    }

    /**
     * Axiom editing happens inline in the window body only, like the classic axiom control: in
     * edit mode (properties panel) the definition shows as the read-only axiom tree, following
     * the {@link dev.ikm.komet.kview.klauthoring.readonly.stringfield.KlReadOnlyStringFieldFactory}
     * precedent.
     */
    @Override
    public KlField<DiTreeEntity> create(ObservableField.Editable<DiTreeEntity> observableFieldEditable, ObservableView observableView, ObservableStamp stamp4field) {
        return new KlReadOnlyDiTreeField(observableFieldEditable.getObservableFeature(), observableView, stamp4field);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Class<? extends KlField<DiTreeEntity>> getFieldInterface() {
        // KlDirectedTreeField is generic, so its class literal is raw and needs this cast.
        return (Class<? extends KlField<DiTreeEntity>>) (Class<?>) KlDirectedTreeField.class;
    }

    @Override
    public Class<? extends KlField<DiTreeEntity>> getFieldImplementation() {
        return KlStatedAxiomDiTreeField.class;
    }

    @Override
    public String getName() {
        return "Stated Axiom DiTree Field Factory";
    }

    @Override
    public String getDescription() {
        return "An inline-editing DiTree field factory for stated logical definitions, committing (or, in a window that publishes, saving uncommitted) each applied edit.";
    }
}
