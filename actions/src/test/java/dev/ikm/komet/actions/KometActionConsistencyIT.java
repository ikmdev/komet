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
package dev.ikm.komet.actions;

import dev.ikm.komet.terms.KometConcept;
import dev.ikm.komet.terms.KometPattern;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.coordinate.Calculators;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.EntityService;
import dev.ikm.tinkar.entity.SemanticEntityVersion;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.terms.EntityFacade;
import org.eclipse.collections.api.list.ImmutableList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every action the starter set defines has exactly one implementation, and every implementation is
 * an action the starter set defines. An action is defined by an {@code Action definition pattern}
 * semantic on its concept; the categories above the actions (read, change, check, navigate) carry
 * none. Only the actions on this module's path are checked: an action a plugin implements is
 * listed in {@link #IMPLEMENTED_BY_PLUGINS}, has no implementation here, and is checked where the
 * plugin is built. An action the starter set defines before Komet has a {@code KometAction} for it
 * is listed by name in {@link #DEFINED_AHEAD_OF_KOMET}, and has no implementation yet.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class KometActionConsistencyIT {

    private static final File PB_STARTER_DATA = new File("target/data/ike-starter-set-reasoned-pb.zip");

    /** Actions the starter set defines that a plugin implements, with the plugin that does. */
    private static final Map<KometConcept, String> IMPLEMENTED_BY_PLUGINS = Map.ofEntries(
            Map.entry(KometConcept.EDIT_DOCUMENT_BLOCK, "komet-claude-plugin"),
            Map.entry(KometConcept.ADD_ANF_STATEMENT, "komet-claude-plugin"),
            Map.entry(KometConcept.EDIT_ANF_STATEMENT, "komet-claude-plugin"),
            Map.entry(KometConcept.PROMOTE_TO_COMPLEX_CONCEPT, "komet-claude-plugin"),
            Map.entry(KometConcept.EDIT_DOCUMENT_SENTENCE, "komet-claude-plugin"),
            Map.entry(KometConcept.ADD_DOCUMENT_BLOCK, "komet-claude-plugin"),
            Map.entry(KometConcept.DELETE_DOCUMENT_BLOCK, "komet-claude-plugin"),
            // Writing a concept set specification (IKE-Network/ike-issues#1445).
            Map.entry(KometConcept.ADD_CONCEPT_SET_SPECIFICATION, "komet-claude-plugin"),
            Map.entry(KometConcept.EDIT_CONCEPT_SET_SPECIFICATION, "komet-claude-plugin"),
            // Making a concept set by its name, and giving it a further name (IKE-Network/ike-issues#1445).
            Map.entry(KometConcept.ADD_CONCEPT_SET, "komet-claude-plugin"),
            Map.entry(KometConcept.ADD_CONCEPT_SET_NAME, "komet-claude-plugin"),
            // The storage actions and export (IKE-Network/ike-issues#1313).
            Map.entry(KometConcept.REMOVE_FROM_KNOWLEDGE_BASE, "komet-stamped-document-plugin"),
            Map.entry(KometConcept.SHARE_DOCUMENT, "komet-stamped-document-plugin"),
            Map.entry(KometConcept.MAKE_DOCUMENT_LOCAL, "komet-stamped-document-plugin"),
            Map.entry(KometConcept.DELETE_DOCUMENT, "komet-stamped-document-plugin"),
            Map.entry(KometConcept.EXPORT_TO_FILE, "kview"),
            Map.entry(KometConcept.IMPORT_FROM_FILE, "kview"));

    /**
     * Actions the starter set defines ahead of Komet, by name (IKE-Network/ike-issues#1468): each
     * has its concept, its definition and its input pattern there, and none has a
     * {@link KometAction} yet. The work is done in an earlier form, or not yet at all:
     * <ul>
     *   <li>the actions the rules engine offers on a menu are its generated actions
     *       ({@code komet/rules});
     *   <li>the Zulip actions are generated actions of komet-claude-plugin;
     *   <li>reading a document, reading a block and finding in a document are tools of the
     *       Assistant ({@code DocumentGraphTools}), and saving the members of a concept set is a
     *       class behind the editor's menu ({@code ConceptSetMemberSave}), both in
     *       komet-claude-plugin; moving a block of a document is not written;
     *   <li>the three link actions are written in the sibling working set komet-links
     *       (IKE-Network/ike-issues#1397), which has not landed.
     * </ul>
     * A name leaves this list when its {@code KometAction} is written: the check then reports the
     * action as implemented here, and it is left out or moved to {@link #IMPLEMENTED_BY_PLUGINS}.
     * A name that the starter set does not define is reported too, so the list cannot go stale.
     */
    private static final Set<String> DEFINED_AHEAD_OF_KOMET = Set.of(
            // The rules engine's menu.
            "Add data property set", "Add feature", "Add interval property set", "Add interval role", "Add is-a",
            "Add necessary set", "Add property set", "Add role", "Add role group", "Add sufficient set",
            "Add to IKE base model", "Add to Komet base model", "Change comparison", "Change feature type",
            "Change interval role type", "Change is-a", "Change role restriction", "Change role type",
            "Change to necessary set", "Change to sufficient set", "Change unit of measure", "Close lower bound",
            "Close upper bound", "New concept from text", "New pattern from text", "Open lower bound",
            "Open upper bound", "Remove axiom", "Remove from IKE base model", "Remove from Komet base model",
            "Set decimal value", "Set integer value", "Set lower bound", "Set text value", "Set truth value",
            "Set upper bound",
            // Zulip.
            "Configure Zulip connection", "Copy component as HTML", "Post component to Zulip",
            // A document, and the members of a concept set.
            "Read document", "Read document block", "Find in document", "Move document block",
            "Save concept set members",
            // Links.
            "Open component", "Open document", "Copy link");

    private ViewCalculator view;
    private Set<Long> definedActions;

    @BeforeAll
    void startStore() {
        assertTrue(PB_STARTER_DATA.exists(), "Starter data must be present at " + PB_STARTER_DATA.getAbsolutePath());
        CachingService.clearAll();
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        new LoadEntitiesFromProtobufFile(PB_STARTER_DATA).compute();
        view = Calculators.View.Default();
        definedActions = EntityService.get().semanticsOfPattern(KometPattern.ACTION_DEFINITION_PATTERN.nid())
                .map(definition -> definition.referencedComponentNid())
                .collect(Collectors.toSet());
    }

    @AfterAll
    void stopStore() {
        PrimitiveData.stop();
    }

    @Test
    void theStarterSetDefinesTheActionsKometBinds() {
        assertTrue(definedActions.contains(KometConcept.ACTIVATE_COMPONENT.nid()), "Activate component is defined");
        assertTrue(definedActions.contains(KometConcept.INACTIVATE_COMPONENT.nid()), "Inactivate component is defined");
        assertTrue(definedActions.contains(KometConcept.EDIT_DOCUMENT_BLOCK.nid()), "Edit document block is defined");
        assertTrue(definedActions.contains(KometConcept.ADD_ANF_STATEMENT.nid()), "Add ANF statement is defined");
        assertTrue(definedActions.contains(KometConcept.EDIT_ANF_STATEMENT.nid()), "Edit ANF statement is defined");
        assertTrue(definedActions.contains(KometConcept.PROMOTE_TO_COMPLEX_CONCEPT.nid()), "Promote to complex concept is defined");
        assertTrue(definedActions.contains(KometConcept.EDIT_DOCUMENT_SENTENCE.nid()), "Edit document sentence is defined");
        assertTrue(definedActions.contains(KometConcept.ADD_DOCUMENT_BLOCK.nid()), "Add document block is defined");
        assertTrue(definedActions.contains(KometConcept.DELETE_DOCUMENT_BLOCK.nid()), "Delete document block is defined");
        assertTrue(definedActions.contains(KometConcept.ADD_CONCEPT_SET_SPECIFICATION.nid()), "Add concept set specification is defined");
        assertTrue(definedActions.contains(KometConcept.EDIT_CONCEPT_SET_SPECIFICATION.nid()), "Edit concept set specification is defined");
        assertTrue(definedActions.contains(KometConcept.ADD_CONCEPT_SET.nid()), "Add concept set is defined");
        assertTrue(definedActions.contains(KometConcept.ADD_CONCEPT_SET_NAME.nid()), "Add concept set name is defined");
        assertTrue(definedActions.contains(KometConcept.REMOVE_FROM_KNOWLEDGE_BASE.nid()), "Remove from knowledge base is defined");
        assertTrue(definedActions.contains(KometConcept.SHARE_DOCUMENT.nid()), "Share document is defined");
        assertTrue(definedActions.contains(KometConcept.MAKE_DOCUMENT_LOCAL.nid()), "Make document local is defined");
        assertTrue(definedActions.contains(KometConcept.DELETE_DOCUMENT.nid()), "Delete document is defined");
        assertTrue(definedActions.contains(KometConcept.EXPORT_TO_FILE.nid()), "Export to file is defined");
        assertTrue(definedActions.contains(KometConcept.IMPORT_FROM_FILE.nid()), "Import from file is defined");
    }

    @Test
    void eachActionsDefinitionNamesItsInputAndResultPatterns() {
        Map<KometConcept, KometPattern> inputs = Map.ofEntries(
                Map.entry(KometConcept.ACTIVATE_COMPONENT, KometPattern.COMPONENT_ACTION_INPUT_PATTERN),
                Map.entry(KometConcept.INACTIVATE_COMPONENT, KometPattern.COMPONENT_ACTION_INPUT_PATTERN),
                Map.entry(KometConcept.EDIT_DOCUMENT_BLOCK, KometPattern.DOCUMENT_BLOCK_EDIT_INPUT_PATTERN),
                Map.entry(KometConcept.ADD_ANF_STATEMENT, KometPattern.ANF_STATEMENT_TREE_INPUT_PATTERN),
                Map.entry(KometConcept.EDIT_ANF_STATEMENT, KometPattern.ANF_STATEMENT_TREE_INPUT_PATTERN),
                Map.entry(KometConcept.PROMOTE_TO_COMPLEX_CONCEPT, KometPattern.COMPLEX_CONCEPT_PROMOTION_INPUT_PATTERN),
                Map.entry(KometConcept.EDIT_DOCUMENT_SENTENCE, KometPattern.DOCUMENT_BLOCK_EDIT_INPUT_PATTERN),
                Map.entry(KometConcept.ADD_DOCUMENT_BLOCK, KometPattern.DOCUMENT_BLOCK_INSERTION_INPUT_PATTERN),
                Map.entry(KometConcept.DELETE_DOCUMENT_BLOCK, KometPattern.COMPONENT_ACTION_INPUT_PATTERN),
                Map.entry(KometConcept.ADD_CONCEPT_SET_SPECIFICATION, KometPattern.CONCEPT_SET_SPECIFICATION_TREE_INPUT_PATTERN),
                Map.entry(KometConcept.EDIT_CONCEPT_SET_SPECIFICATION, KometPattern.CONCEPT_SET_SPECIFICATION_TREE_INPUT_PATTERN),
                Map.entry(KometConcept.ADD_CONCEPT_SET, KometPattern.CONCEPT_SET_INPUT_PATTERN),
                Map.entry(KometConcept.ADD_CONCEPT_SET_NAME, KometPattern.CONCEPT_SET_NAME_INPUT_PATTERN),
                Map.entry(KometConcept.REMOVE_FROM_KNOWLEDGE_BASE, KometPattern.DATA_GROUP_INPUT_PATTERN),
                Map.entry(KometConcept.SHARE_DOCUMENT, KometPattern.DATA_GROUP_INPUT_PATTERN),
                Map.entry(KometConcept.MAKE_DOCUMENT_LOCAL, KometPattern.DATA_GROUP_INPUT_PATTERN),
                Map.entry(KometConcept.DELETE_DOCUMENT, KometPattern.DATA_GROUP_INPUT_PATTERN),
                Map.entry(KometConcept.EXPORT_TO_FILE, KometPattern.FILE_EXPORT_INPUT_PATTERN),
                Map.entry(KometConcept.IMPORT_FROM_FILE, KometPattern.FILE_IMPORT_INPUT_PATTERN));
        List<String> problems = new ArrayList<>();
        inputs.forEach((action, input) -> {
            List<SemanticEntityVersion> definitions = EntityService.get()
                    .semanticsForComponentOfPattern(action.nid(), KometPattern.ACTION_DEFINITION_PATTERN.nid())
                    .map(definition -> view.latest(definition).get()).toList();
            if (definitions.size() != 1) {
                problems.add(action + " has " + definitions.size() + " definitions");
                return;
            }
            ImmutableList<Object> fields = definitions.getFirst().fieldValues();
            if (((EntityFacade) fields.get(0)).nid() != input.nid()) {
                problems.add(action + " takes " + view.getDescriptionTextOrNid(((EntityFacade) fields.get(0)).nid()) + ", not " + input);
            }
            if (((EntityFacade) fields.get(1)).nid() != KometPattern.VERSION_CHANGE_RESULT_PATTERN.nid()) {
                problems.add(action + " reports " + view.getDescriptionTextOrNid(((EntityFacade) fields.get(1)).nid()));
            }
        });
        assertEquals(List.of(), problems);
    }

    @Test
    void everyDefinedActionHasExactlyOneImplementation() {
        List<String> problems = new ArrayList<>();
        Set<Long> inPlugins = IMPLEMENTED_BY_PLUGINS.keySet().stream().map(KometConcept::nid).collect(Collectors.toSet());
        Set<String> definedAhead = new TreeSet<>();
        for (long action : definedActions) {
            String name = view.getDescriptionTextOrNid(action);
            boolean ahead = DEFINED_AHEAD_OF_KOMET.contains(name);
            if (ahead) {
                definedAhead.add(name);
            }
            long implementations = KometActions.all().stream().filter(a -> a.concept().nid() == action).count();
            long expected = inPlugins.contains(action) || ahead ? 0 : 1;
            if (implementations != expected) {
                problems.add(name + " has " + implementations + " implementations here, not " + expected);
            }
        }
        new TreeSet<>(DEFINED_AHEAD_OF_KOMET).stream().filter(name -> !definedAhead.contains(name))
                .forEach(name -> problems.add(name + " is listed as defined ahead of Komet but has no Action definition"));
        IMPLEMENTED_BY_PLUGINS.keySet().stream().filter(action -> !definedActions.contains(action.nid()))
                .forEach(action -> problems.add(action + " is listed as a plugin's action but has no Action definition"));
        assertEquals(List.of(), problems);
    }

    @Test
    void everyImplementationIsADefinedActionBeneathKometAction() {
        List<String> problems = new ArrayList<>();
        for (KometAction action : KometActions.all()) {
            String name = action.getClass().getName() + " (" + view.getDescriptionTextOrNid(action.concept().nid()) + ")";
            if (!definedActions.contains(action.concept().nid())) {
                problems.add(name + " implements a concept with no Action definition");
            }
            if (!view.navigationCalculator().descendentsOf(KometConcept.KOMET_ACTION).contains(action.concept().nid())) {
                problems.add(name + " implements a concept that is not a Komet action");
            }
        }
        assertEquals(List.of(), problems);
        assertTrue(KometActions.all().stream().anyMatch(a -> EntityFacade.same(a.concept(), KometConcept.INACTIVATE_COMPONENT)),
                "Komet's own actions are found");
    }
}
