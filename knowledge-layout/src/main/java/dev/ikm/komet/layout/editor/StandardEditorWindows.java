package dev.ikm.komet.layout.editor;

import dev.ikm.komet.terms.KometConcept;
import dev.ikm.komet.layout.KlPatternSemanticsFactories;
import dev.ikm.komet.layout.PatternDefinitionSeeder;
import dev.ikm.komet.layout.PatternDefinitionTerms;
import dev.ikm.komet.layout.editor.model.EditorFieldModel;
import dev.ikm.komet.layout.editor.model.EditorPatternModel;
import dev.ikm.komet.layout.editor.model.EditorPatternRequirement;
import dev.ikm.komet.layout.editor.model.EditorPatternSemanticFilter;
import dev.ikm.komet.layout.editor.model.EditorSectionModel;
import dev.ikm.komet.layout.editor.model.EditorWindowModel;
import dev.ikm.komet.layout.editor.model.EditorWindowType;
import dev.ikm.komet.layout.editor.property.StandardPatternProperties;
import dev.ikm.komet.preferences.KometPreferences;
import dev.ikm.tinkar.common.service.RemoteConceptSearchService;
import dev.ikm.tinkar.common.service.ServiceLifecycleManager;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.terms.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Comparator;
import java.util.List;
import java.util.prefs.BackingStoreException;

import static dev.ikm.komet.preferences.KLEditorPreferences.KL_EDITOR_WINDOWS;
import static dev.ikm.komet.preferences.KLEditorPreferences.KL_MAIN_SECTION;

/**
 * Seeds the standard (application-provided) KL Windows into the standard-windows folder of the
 * KL Editor 'App' preferences. Standard windows are pre-designed layouts that ship with the
 * application, as opposed to the layouts the user designs in the KL Editor (which live in the
 * user-windows folder).
 */
public final class StandardEditorWindows {

    private static final Logger LOG = LoggerFactory.getLogger(StandardEditorWindows.class);

    /** Title of the standard Concept window. */
    public static final String CONCEPT_WINDOW = "Concept";

    /** Title of the standard Pattern window. */
    public static final String PATTERN_WINDOW = "Pattern";

    /**
     * Title of the standard Semantic window. Unlike the other two it names no seeded definition: a
     * semantic's pattern differs from window to window, so its definition is generated for the
     * pattern each time a window opens (see {@link #createSemanticWindow}).
     */
    public static final String SEMANTIC_WINDOW = "Semantic";

    /** Name of the standard Semantic window's section showing what the semantic is about. */
    public static final String REFERENCE_COMPONENT_SECTION_NAME = "Reference Component";

    /** Name of the standard Semantic window's section holding the semantic's fields. */
    private static final String SEMANTIC_DETAILS_SECTION_NAME = "Semantic Details";

    /** Name of the section holding the Description pattern, in both standard windows. */
    private static final String DESCRIPTION_SECTION_NAME = "Description";

    /**
     * Version of the standard window definitions authored below. Bump this whenever a standard
     * window's definition changes: seeded definitions carrying an older version are removed and
     * re-seeded from the current code, so application-shipped windows never go stale in the
     * preferences. User-authored windows live in the user-windows folder and are untouched.
     */
    private static final int CURRENT_STANDARD_WINDOWS_VERSION = 14;

    /** Preferences key holding the version the seeded standard windows were created from. */
    private static final String STANDARD_WINDOWS_VERSION_KEY = "STANDARD-WINDOWS-VERSION";

    private StandardEditorWindows() {
    }

    /**
     * Creates any standard window definitions not yet present in the given standard-windows
     * preferences folder. Definitions seeded by an older application version
     * ({@link #CURRENT_STANDARD_WINDOWS_VERSION}) are removed first and re-seeded from the current code.
     * This runs before every standard-window load (journal load and window summoning), so a
     * removed definition is always re-created before anything reads it.
     *
     * @param standardWindowsPreferences the kl-editor-app/standard-windows preferences node
     * @param viewCalculator             the view calculator used to resolve the pattern definitions
     */
    public static void ensureStandardWindows(KometPreferences standardWindowsPreferences,
                                             ViewCalculator viewCalculator) {
        // The standard Pattern window is composed from the pattern-definition patterns, so make
        // sure they exist in the data store before any window definition is created from them.
        PatternDefinitionSeeder.ensureSeeded(viewCalculator);

        if (standardWindowsPreferences.getInt(STANDARD_WINDOWS_VERSION_KEY, 0) != CURRENT_STANDARD_WINDOWS_VERSION) {
            removeStandardWindows(standardWindowsPreferences);
            standardWindowsPreferences.putInt(STANDARD_WINDOWS_VERSION_KEY, CURRENT_STANDARD_WINDOWS_VERSION);
        }

        if (!isSaved(standardWindowsPreferences, CONCEPT_WINDOW)) {
            saveConceptWindow(standardWindowsPreferences, viewCalculator);
        }
        if (!isSaved(standardWindowsPreferences, PATTERN_WINDOW)) {
            savePatternWindow(standardWindowsPreferences, viewCalculator);
        }
    }

    /**
     * Whether the window is both listed and actually written. The list alone is not enough: a
     * seeding that failed part way can leave the title listed with no window definition behind it,
     * which then fails every load with "Can't load section (main section) from preferences".
     */
    private static boolean isSaved(KometPreferences standardWindowsPreferences, String windowTitle) {
        return standardWindowsPreferences.getList(KL_EDITOR_WINDOWS).contains(windowTitle)
                && standardWindowsPreferences.node(windowTitle).get(KL_MAIN_SECTION).isPresent();
    }

    /**
     * Removes every seeded standard window definition (their window nodes and the window list),
     * so the seeding in {@link #ensureStandardWindows} re-creates them from the current code.
     */
    private static void removeStandardWindows(KometPreferences standardWindowsPreferences) {
        for (String windowTitle : standardWindowsPreferences.getList(KL_EDITOR_WINDOWS)) {
            try {
                standardWindowsPreferences.node(windowTitle).removeNode();
            } catch (BackingStoreException e) {
                LOG.warn("Failed to remove outdated standard window '{}': {}", windowTitle, e.getMessage());
            }
        }
        standardWindowsPreferences.putList(KL_EDITOR_WINDOWS, List.of());
    }

    /**
     * The standard Concept window: a main "Description" section laying the Description pattern out in
     * two rows — fully qualified names and other names side by side, definitions spanning both
     * columns below them (see
     * {@link #populateConceptDescriptionSection}) — plus an "Axiom" section with the Inferred
     * definition pattern on top and the Stated definition pattern below it. The fully qualified name
     * column and the Stated definition pattern are required when the window is opened in the Journal
     * in create mode.
     */
    private static void saveConceptWindow(KometPreferences standardWindowsPreferences,
                                          ViewCalculator viewCalculator) {
        EditorWindowModel window = new EditorWindowModel();
        window.setTitle(CONCEPT_WINDOW);
        window.setWindowType(EditorWindowType.STANDARD_CONCEPT);
        window.setTimelineVisible(true);

        // Description
        populateConceptDescriptionSection(viewCalculator, window.getMainSection());

        // Axiom
        EditorSectionModel axiomSection = createAxiomSection(viewCalculator);
        window.getAdditionalSections().add(axiomSection);

        window.save(standardWindowsPreferences);
    }

    /**
     * Turns the separator between consecutive semantics off for every pattern in the section. Applied
     * to the section in one pass rather than pattern by pattern, so a pattern added to it later comes
     * without separators too.
     *
     * <p>Separators are a Standard-factory property ({@link StandardPatternProperties}), so a pattern
     * shown through another factory — the Table factory lays its semantics out as table rows — has no
     * such property and is left alone.
     */
    private static void hideSemanticSeparators(EditorSectionModel section) {
        for (EditorPatternModel pattern : section.getPatterns()) {
            if (pattern.getFactoryProperties() instanceof StandardPatternProperties standardProperties) {
                standardProperties.setSeparatorVisible(false);
            }
        }
    }

    /**
     * Lays the passed in section out as the standard Concept window's Description section: the
     * name columns both standard windows share (see {@link #populateDescriptionNameColumns}), plus
     * the Description pattern placed a third time for the definitions, spanning both columns on the
     * row below the names.
     */
    private static void populateConceptDescriptionSection(ViewCalculator viewCalculator,
                                                          EditorSectionModel descriptionSection) {
        populateDescriptionNameColumns(viewCalculator, descriptionSection);

        // Definition
        EditorPatternModel definitions = createDescriptionColumn(viewCalculator,
                "Definition:", KernelConcept.DEFINITION_DESCRIPTION_TYPE, 0);
        definitions.setRowIndex(1);
        definitions.setColumnSpan(2);
        descriptionSection.getPatterns().add(definitions);

        hideSemanticSeparators(descriptionSection);
    }

    /**
     * Lays the passed in section out as the two-column Description row both standard windows share:
     * the Description pattern placed once per column — fully qualified names on the left, other
     * names on the right — each placement showing only the descriptions of its own type (see
     * {@link EditorPatternSemanticFilter}) under its own title, and only their text (the language,
     * case significance and description type of every row would repeat what the placement already
     * says). Separators are the caller's concern (see {@link #hideSemanticSeparators}), applied once
     * every pattern is placed.
     *
     * <p>The fully qualified name placement is the required one, refined so the window's component
     * can only be created once it has a fully qualified name — the same requirement the section
     * carried when it held a single unfiltered Description pattern.
     */
    private static void populateDescriptionNameColumns(ViewCalculator viewCalculator,
                                                       EditorSectionModel descriptionSection) {
        ensureLocallyResolvable(viewCalculator, KernelPattern.DESCRIPTION_PATTERN);

        // Named here rather than left to the section's auto-naming, which would take the name from the
        // authored title of the first pattern placed in it ("Fully qualified names:").
        descriptionSection.setName(DESCRIPTION_SECTION_NAME);

        descriptionSection.setNumberColumns(2);

        // FQN
        EditorPatternModel fullyQualifiedNames = createDescriptionColumn(viewCalculator,
                "Fully qualified names:", KernelConcept.FULLY_QUALIFIED_NAME_DESCRIPTION_TYPE, 0);
        fullyQualifiedNames.setRequired(true);
        requireFullyQualifiedName(fullyQualifiedNames, viewCalculator);

        // Other name
        EditorPatternModel otherNames = createDescriptionColumn(viewCalculator,
                "Other names:", KernelConcept.REGULAR_NAME_DESCRIPTION_TYPE, 1);

        descriptionSection.getPatterns().addAll(fullyQualifiedNames, otherNames);
    }

    /**
     * One column of the Description section: the Description pattern placed in the passed in column,
     * titled, showing only the descriptions holding the passed in description type, and of those only
     * their text.
     */
    private static EditorPatternModel createDescriptionColumn(ViewCalculator viewCalculator, String title,
                                                              ConceptFacade descriptionType,
                                                              int columnIndex) {
        EditorPatternModel descriptionColumn =
                new EditorPatternModel(viewCalculator, KernelPattern.DESCRIPTION_PATTERN.nid());
        descriptionColumn.setTitle(title);
        descriptionColumn.setTitleVisible(true);
        descriptionColumn.setColumnIndex(columnIndex);

        filterByDescriptionType(descriptionColumn, descriptionType, viewCalculator);
        showDescriptionTextOnly(descriptionColumn, viewCalculator);

        return descriptionColumn;
    }

    /**
     * Shows only the semantics holding {@code descriptionType} in the Description pattern's
     * "Description type" field (see {@link EditorPatternSemanticFilter}).
     */
    private static void filterByDescriptionType(EditorPatternModel descriptionPattern,
                                                ConceptFacade descriptionType,
                                                ViewCalculator viewCalculator) {
        ensureLocallyResolvable(viewCalculator, descriptionType);

        viewCalculator.latestPatternEntityVersion(KernelPattern.DESCRIPTION_PATTERN).ifPresent(patternVersion -> {
            EditorPatternSemanticFilter descriptionTypeFilter = new EditorPatternSemanticFilter();
            descriptionTypeFilter.getFieldConstraints().put(
                    patternVersion.indexForMeaning(KernelConcept.DESCRIPTION_TYPE),
                    descriptionType.toProxy());
            descriptionPattern.getSemanticFilters().add(descriptionTypeFilter);
        });
    }

    /**
     * Reduces the pattern's displayed fields to the description's text, shown without its field title:
     * the column's own title names what the text is.
     */
    private static void showDescriptionTextOnly(EditorPatternModel descriptionPattern,
                                                ViewCalculator viewCalculator) {
        viewCalculator.latestPatternEntityVersion(KernelPattern.DESCRIPTION_PATTERN).ifPresent(patternVersion -> {
            int textFieldIndex = patternVersion.indexForMeaning(KernelConcept.TEXT_FOR_DESCRIPTION);
            descriptionPattern.getVisibleFields().removeIf(field -> field.getIndex() != textFieldIndex);
            descriptionPattern.getVisibleFields().forEach(textField -> {
                // The fields were laid out one per row in pattern order, so the text field kept the row
                // of its index — with the fields above it gone, it moves up to the first row.
                textField.setRowIndex(0);
                textField.setTitleVisible(false);
            });
        });
    }

    /**
     * The standard Pattern window: the pattern is defined through the pattern-definition patterns —
     * a "Pattern Definition" section with the Meaning and Purpose pattern laid out in two columns
     * (meaning left, purpose right), a "Description" section laying the Description pattern out in
     * the same two name columns as the Concept window (see
     * {@link #populateDescriptionNameColumns}), and a "Fields" section with the Fields pattern shown
     * as a table (one row per field of the pattern being defined, showing the field's meaning and
     * then its data type — the field-purpose column is left out). The Meaning and Purpose pattern and the fully
     * qualified name column are required when the window is opened in the Journal in create mode —
     * so, as in the Concept window, the pattern can only be created once it has a fully qualified
     * name; Fields is not required (a membership pattern has no fields). Once the pattern exists
     * (the window is in edit mode) neither the Meaning and Purpose pattern nor the Fields pattern
     * accepts new semantics — a pattern has one meaning and purpose, and its fields are fixed — and a
     * committed field's data type can no longer be changed.
     * Unlike the Concept window it keeps the default grey
     * chrome (see the concept-window-theme rules in kview.css, applied only to
     * {@link EditorWindowType#STANDARD_CONCEPT}).
     */
    private static void savePatternWindow(KometPreferences standardWindowsPreferences,
                                          ViewCalculator viewCalculator) {
        EditorWindowModel window = new EditorWindowModel();
        window.setTitle(PATTERN_WINDOW);
        window.setWindowType(EditorWindowType.STANDARD_PATTERN);

        // Definition
        EditorSectionModel definitionSection = window.getMainSection();
        populateDefinitionSection(viewCalculator, definitionSection);

        // Description
        EditorSectionModel descriptionSection = createPatternDescriptionSection(viewCalculator);
        window.getAdditionalSections().add(descriptionSection);

        // Fields
        EditorSectionModel fieldsSection = createFieldsSection(viewCalculator);
        window.getAdditionalSections().add(fieldsSection);

        window.save(standardWindowsPreferences);
    }

    /**
     * The standard Semantic window for semantics of the passed in pattern: a main "Reference
     * Component" section, which places no pattern (the window shows the semantic's reference
     * component in it), and a "Semantic Details" section placing the pattern with every one of its
     * fields, two to a row when the pattern has more than one.
     *
     * <p>The definition is built in memory and returned, never saved: there is one per pattern, and
     * it follows from the pattern alone. Each window gets its own instance, so nothing is shared
     * with the KL Editor or between windows. The window frames the semantic itself rather than a
     * component semantics are on, so the placed pattern stands for that one semantic: it is
     * required, since the window has nothing to create until its fields exist, and it accepts no
     * second semantic.
     *
     * @param viewCalculator the view calculator used to resolve the pattern definition
     * @param patternNid     the pattern of the semantics the window shows
     * @return the window definition
     */
    public static EditorWindowModel createSemanticWindow(ViewCalculator viewCalculator, long patternNid) {
        EditorWindowModel window = new EditorWindowModel();
        window.setTitle(SEMANTIC_WINDOW);
        window.setWindowType(EditorWindowType.STANDARD_SEMANTIC);

        // Reference Component
        window.getMainSection().setName(REFERENCE_COMPONENT_SECTION_NAME);

        // Semantic Details
        EditorSectionModel detailsSection = new EditorSectionModel();
        detailsSection.setName(SEMANTIC_DETAILS_SECTION_NAME);

        EditorPatternModel pattern = new EditorPatternModel(viewCalculator, patternNid);
        pattern.setRequired(true);
        pattern.setAllowNewSemantics(false);

        List<EditorFieldModel> fields = pattern.getVisibleFields();
        if (fields.size() > 1 && pattern.getFactoryProperties() instanceof StandardPatternProperties standardProperties) {
            standardProperties.setNumberColumns(2);
            for (int position = 0; position < fields.size(); position++) {
                fields.get(position).setRowIndex(position / 2);
                fields.get(position).setColumnIndex(position % 2);
            }
        }

        detailsSection.getPatterns().add(pattern);
        window.getAdditionalSections().add(detailsSection);

        return window;
    }

    private static EditorSectionModel createAxiomSection(ViewCalculator viewCalculator) {
        EditorSectionModel axiomSection = new EditorSectionModel();
        axiomSection.setName("Axiom");

        EditorPatternModel inferredDefinitionPattern = new EditorPatternModel(viewCalculator,
                KernelPattern.EL_PLUS_PLUS_INFERRED_AXIOMS_PATTERN.nid());
        EditorPatternModel statedDefinitionPattern = new EditorPatternModel(viewCalculator,
                KernelPattern.EL_PLUS_PLUS_STATED_AXIOMS_PATTERN.nid());
        // Required like in the classic concept window: the concept can only be created once its
        // stated definition has a necessary or sufficient set (the required check is
        // definition-aware for this pattern, not just semantic-existence).
        statedDefinitionPattern.setRequired(true);
        statedDefinitionPattern.setRowIndex(1);
        axiomSection.getPatterns().addAll(inferredDefinitionPattern, statedDefinitionPattern);
        return axiomSection;
    }

    /**
     * Refines the Description pattern's required flag ({@link EditorPatternRequirement}): at least one
     * of its semantics must hold "Fully qualified name description type" in the pattern's
     * "Description type" field, so the window's component can only be created once it has a fully
     * qualified name.
     */
    private static void requireFullyQualifiedName(EditorPatternModel descriptionPattern,
                                                  ViewCalculator viewCalculator) {
        ensureLocallyResolvable(viewCalculator, KernelConcept.FULLY_QUALIFIED_NAME_DESCRIPTION_TYPE);

        viewCalculator.latestPatternEntityVersion(KernelPattern.DESCRIPTION_PATTERN).ifPresent(patternVersion -> {
            EditorPatternRequirement fullyQualifiedNameRequirement = new EditorPatternRequirement();
            fullyQualifiedNameRequirement.getFieldConstraints().put(
                    patternVersion.indexForMeaning(KernelConcept.DESCRIPTION_TYPE),
                    KernelConcept.FULLY_QUALIFIED_NAME_DESCRIPTION_TYPE.toProxy());
            descriptionPattern.getRequirements().add(fullyQualifiedNameRequirement);
        });
    }

    /**
     * If {@code concept} has no local description text — e.g. a remote-backed provider whose
     * local entity store starts empty and only loads entities on demand — fetches its full
     * entity graph from the active {@link RemoteConceptSearchService} so its name resolves
     * normally afterward. No-op when the concept already resolves locally, or when no remote
     * search service is active (plain local providers always have core kernel concepts
     * loaded from starter data).
     */
    private static void ensureLocallyResolvable(ViewCalculator viewCalculator, EntityFacade concept) {
        if (viewCalculator.getRegularDescriptionText(concept).isPresent()
                || viewCalculator.getFullyQualifiedNameText(concept).isPresent()) {
            return;
        }
        ServiceLifecycleManager.get().getRunningService(RemoteConceptSearchService.class)
                .ifPresent(remote -> {
                    try {
                        remote.loadConceptWithSemantics(concept.publicId().asUuidList().toList());
                    } catch (Exception e) {
                        LOG.warn("Failed to load {} from remote backend: {}", concept, e.getMessage());
                    }
                });
    }

    private static EditorSectionModel createFieldsSection(ViewCalculator viewCalculator) {
        EditorSectionModel fieldsSection = new EditorSectionModel();
        fieldsSection.setName("Fields");
        EditorPatternModel fieldsPattern = new EditorPatternModel(viewCalculator,
                PatternDefinitionTerms.FIELDS_PATTERN.nid());
        KlPatternSemanticsFactories.byClassName(KlPatternSemanticsFactories.TABLE_FACTORY_CLASS_NAME)
                .ifPresent(fieldsPattern::setFactory);
        arrangeFieldColumns(fieldsPattern, viewCalculator);
        // The fields of a committed pattern are fixed: no field can be added once the pattern exists,
        // and an existing field keeps its data type (its meaning can still be corrected).
        fieldsPattern.setAllowNewSemantics(false);
        fixFieldDataType(fieldsPattern, viewCalculator);
        fieldsSection.getPatterns().add(fieldsPattern);
        return fieldsSection;
    }

    /**
     * Makes the Fields pattern's "Field data type" field not editable, so the data type of a committed
     * field is shown in the Journal's edit form but can't be changed (see
     * {@link EditorPatternModel#fieldEditableProperty(int)}).
     */
    private static void fixFieldDataType(EditorPatternModel fieldsPattern, ViewCalculator viewCalculator) {
        viewCalculator.latestPatternEntityVersion(PatternDefinitionTerms.FIELDS_PATTERN).ifPresent(patternVersion ->
                fieldsPattern.fieldEditableProperty(patternVersion.indexForMeaning(KometConcept.FIELD_DEFINITION_DATA_TYPE_FIELD)).set(false));
    }

    /**
     * Arranges the Fields pattern's placement so the Fields table shows each field as its meaning
     * followed by its data type: the "Field purpose" field is removed, and the meaning field is
     * moved in front of the data-type field (the pattern defines data type first, meaning last).
     */
    private static void arrangeFieldColumns(EditorPatternModel fieldsPattern,
                                            ViewCalculator viewCalculator) {
        viewCalculator.latestPatternEntityVersion(PatternDefinitionTerms.FIELDS_PATTERN).ifPresent(patternVersion -> {
            int purposeFieldIndex = patternVersion.indexForMeaning(KometConcept.FIELD_DEFINITION_PURPOSE_FIELD);
            fieldsPattern.getVisibleFields().removeIf(field -> field.getIndex() == purposeFieldIndex);

            int meaningFieldIndex = patternVersion.indexForMeaning(KometConcept.FIELD_DEFINITION_MEANING_FIELD);
            fieldsPattern.getVisibleFields().sort(Comparator.comparingInt(
                    field -> field.getIndex() == meaningFieldIndex ? -1 : field.getIndex()));
        });
    }

    private static EditorSectionModel createPatternDescriptionSection(ViewCalculator viewCalculator) {
        EditorSectionModel descriptionSection = new EditorSectionModel();
        populateDescriptionNameColumns(viewCalculator, descriptionSection);
        hideSemanticSeparators(descriptionSection);
        return descriptionSection;
    }

    private static void populateDefinitionSection(ViewCalculator viewCalculator, EditorSectionModel definitionSection) {
        definitionSection.setName("Pattern Definition");
        EditorPatternModel meaningAndPurposePattern = new EditorPatternModel(viewCalculator,
                PatternDefinitionTerms.MEANING_AND_PURPOSE_PATTERN.nid());
        meaningAndPurposePattern.setRequired(true);
        // A pattern has exactly one meaning and purpose: the semantic created with the pattern can be
        // edited, but no second one can be added once the pattern exists.
        meaningAndPurposePattern.setAllowNewSemantics(false);

        // The pattern's two fields side by side — meaning in the left column, purpose in the right
        // (the pattern defines them in that order) — rather than stacked one per row.
        if (meaningAndPurposePattern.getFactoryProperties() instanceof StandardPatternProperties standardProperties) {
            standardProperties.setNumberColumns(2);
        }
        for (EditorFieldModel field : meaningAndPurposePattern.getVisibleFields()) {
            field.setRowIndex(0);
            field.setColumnIndex(field.getIndex());
        }

        definitionSection.getPatterns().add(meaningAndPurposePattern);
    }
}
