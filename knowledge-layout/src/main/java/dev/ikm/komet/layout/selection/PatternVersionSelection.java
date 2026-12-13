package dev.ikm.komet.layout.selection;

import dev.ikm.komet.terms.KometConcept;
import dev.ikm.komet.layout.selection.element.FieldDefinitionSelection;
import dev.ikm.komet.layout.selection.element.PatternAttributeSelection;
import dev.ikm.komet.layout.selection.element.StampElementSelection;
import dev.ikm.tinkar.common.binary.Decoder;
import dev.ikm.tinkar.common.binary.DecoderInput;
import dev.ikm.tinkar.common.id.PublicId;
import dev.ikm.tinkar.entity.*;
import dev.ikm.tinkar.terms.ConceptEnumerationFacade;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.EntityFacade;
import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.list.MutableList;

import java.util.Optional;

/**
 * Represents the selectedAttribute of a particular version of a pattern identified by a stamp.
 * This record includes multiple attributes that define the characteristics and metadata of the pattern version.
 * It implements the VersionSelection interface, ensuring compliance with version selectedAttribute criteria.
 *
 * @param stampPublicId the public identifier of the version's stamp.
 * @param selectedStampElements an immutable list of fields selected for the version's stamp.
 * @param selectedPatternAttributes an immutable list of attributes that further describe the selected pattern.
 * @param selectedFieldDefinitions an immutable list of field definitions that are selected for this pattern version.
 */
public record PatternVersionSelection(PublicId componentPublicId, PublicId stampPublicId,
                                      ImmutableList<StampElement> selectedStampElements,
                                      ImmutableList<PatternAttribute> selectedPatternAttributes,
                                      ImmutableList<FieldDefinitionSelection> selectedFieldDefinitions)
        implements VersionSelection {

    private static ImmutableList<FieldAttribute> selectableFieldAttributes = Lists.immutable.of(FieldAttribute.values());

    /**
     * The PatternAttribute enum represents the various attributes that can be
     * selected within a pattern version. These attributes provide
     * additional context and metadata for the pattern.
     *
     * It includes the following constants:
     * - PATTERN_MEANING: the meaning the pattern declares.
     * - PATTERN_PURPOSE: the purpose the pattern declares.
     */
    public enum PatternAttribute implements ConceptEnumerationFacade<PatternAttribute> {

            PATTERN_MEANING(KometConcept.PATTERN_MEANING_FIELD),
            PATTERN_PURPOSE(KometConcept.PATTERN_PURPOSE_FIELD);

            final ConceptFacade conceptForEnum;

            PatternAttribute(ConceptFacade conceptForEnum) {
                this.conceptForEnum = conceptForEnum;
            }

            @Override
            public ConceptFacade conceptForEnum() {
                return conceptForEnum;
            }

        @Decoder
        public static PatternAttribute decode(DecoderInput in) {
            return ConceptEnumerationFacade.decode(in, PatternAttribute.class);
        }

    }

    public enum FieldAttribute implements ConceptEnumerationFacade<FieldAttribute> {

        FIELD_MEANING(KometConcept.FIELD_DEFINITION_MEANING_FIELD),
        FIELD_PURPOSE(KometConcept.FIELD_DEFINITION_PURPOSE_FIELD),
        FIELD_DATA_TYPE(KometConcept.FIELD_DEFINITION_DATA_TYPE_FIELD);

        final ConceptFacade conceptForEnum;

        FieldAttribute(ConceptFacade conceptForEnum) {
            this.conceptForEnum = conceptForEnum;
        }

        @Override
        public ConceptFacade conceptForEnum() {
            return conceptForEnum;
        }

        @Decoder
        public static FieldAttribute decode(DecoderInput in) {
            return ConceptEnumerationFacade.decode(in, FieldAttribute.class);
        }

    }

    @SuppressWarnings("removal")
    @Override
    public ImmutableList<SelectableElement> dataElements() {
        MutableList<SelectableElement> selectableElements = Lists.mutable.of();
        for (StampElement selection: StampElement.values()) {
            selectableElements.add(new StampElementSelection(selection));
        }
        for (PatternAttribute patternAttribute: PatternAttribute.values()) {
            selectableElements.add(new PatternAttributeSelection(patternAttribute));
        }
        Optional<PatternEntity<PatternEntityVersion>> optionalPattern = EntityHandle.get(componentPublicId).asPattern()
                .filter(e -> !e.canceled()).map(e -> (PatternEntity<PatternEntityVersion>) e);
        optionalPattern.ifPresent(patternEntity -> {
            patternEntity.getVersion(stampPublicId).ifPresent(patternVersion -> {
                selectableElements.add(new PatternAttributeSelection(PatternAttribute.PATTERN_MEANING));
                selectableElements.add(new PatternAttributeSelection(PatternAttribute.PATTERN_PURPOSE));
                for (int index = 0; index < patternVersion.fieldDefinitions().size(); index++) {
                    for (FieldDefinitionSelection fieldDefinitionSelection: selectedFieldDefinitions) {
                        selectableElements.add(fieldDefinitionSelection);
                    }
                }
            });
        });

        return selectableElements.toImmutable();
    }

    @Override
    public ImmutableList<SelectableElement> selectedDataElements() {
        MutableList<SelectableElement> selectedDataElements = Lists.mutable.of();
        for (StampElement selection: selectedStampElements) {
            selectedDataElements.add(new StampElementSelection(selection));
        }
        for (PatternAttribute patternAttribute: selectedPatternAttributes) {
            selectedDataElements.add(new PatternAttributeSelection(patternAttribute));

        }
        for (FieldDefinitionSelection fieldDefinitionSelection: selectedFieldDefinitions) {
            selectedDataElements.add(fieldDefinitionSelection);
        }
        return selectedDataElements.toImmutable();
    }
}
