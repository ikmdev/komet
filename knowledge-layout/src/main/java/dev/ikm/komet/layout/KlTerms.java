package dev.ikm.komet.layout;

import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.EntityProxy;

import java.util.UUID;

public class KlTerms {
    public static final EntityProxy.Concept CHANGE_VIEW = EntityProxy.Concept.make( "Change View", UUID.fromString("fe16b994-a15f-4fbb-8e89-edd6f0b57717"));
    public static final EntityProxy.Concept CHANGE_FOCUS = EntityProxy.Concept.make( "Change Focus", UUID.fromString("1b39f53a-f32a-4e5b-b487-abf9d9dd81ad"));

    public static final EntityProxy.Concept COMPONENT_CHANGED = EntityProxy.Concept.make( "Component Changed", UUID.fromString("b1f2d4ab-8ac1-4d0b-9de4-61bf70be907e"));
    public static final EntityProxy.Concept FIELD_CHANGED = EntityProxy.Concept.make( "Field Changed", UUID.fromString("d5ecc848-b25d-451e-adc6-08b895363a02"));

    public static final EntityProxy.Concept COMMITTED_CHANGE = EntityProxy.Concept.make( "Commited Change", UUID.fromString("6b9c9f6f-558d-497a-b638-91ef029b5158"));
    public static final EntityProxy.Concept UNCOMMITTED_CHANGE = EntityProxy.Concept.make( "Uncommitted Change", UUID.fromString("5265e678-99de-4707-8522-658fd2d60b76"));

    // The parts of a pattern and of a semantic that the pattern editor names are the starter set's:
    // KometConcept.PATTERN_MEANING_FIELD, PATTERN_PURPOSE_FIELD, FIELD_DEFINITION_MEANING_FIELD,
    // FIELD_DEFINITION_PURPOSE_FIELD, FIELD_DEFINITION_DATA_TYPE_FIELD and SEMANTIC_FIELD_FIELD
    // (IKE-Network/ike-issues#1468, row KC1). Komet had six concepts of its own for them here.

    /**
     * The module Komet once stamped a pattern's defaults semantic with (see {@code PatternFieldDefaults}).
     * Defaults are written in the starter set's Defaults and templates module now
     * ({@code DefaultsTemplateTerm.DEFAULTS_AND_TEMPLATES_MODULE}, IKE-Network/ike-issues#1468, row KC1).
     * This identity stays only so that the defaults a knowledge base already has from before are
     * still read as defaults; nothing is written with it.
     */
    public static final EntityProxy.Concept FORMER_FIELD_DEFAULTS_MODULE = EntityProxy.Concept.make("Field defaults module", UUID.fromString("ac383ac9-6b2f-48f7-aa7d-5f7ce27b7ab7"));

}
