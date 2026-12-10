package dev.ikm.komet.kview.klfields.test;

import dev.ikm.komet.kview.klfields.KlDiTreeEditorFieldFactory;
import dev.ikm.komet.kview.klfields.KlDiTreeEditorFields;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.coordinate.Calculators;
import dev.ikm.tinkar.coordinate.logic.LogicCoordinateRecord;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.terms.KernelPattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The editor of a tree field is found by the pattern of its semantic
 * (IKE-Network/ike-issues#1445): the stated definition has the axiom tree, as it had when the
 * field helper tested for that one pattern itself, and a tree of a pattern no editor is provided
 * for has none, so it is drawn read-only.
 */
class KlDiTreeEditorFieldsTest {

    @BeforeAll
    static void startEphemeralStore() throws Exception {
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("klfield-tree-editor-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    @Test
    @DisplayName("The stated definition's tree is edited by the axiom tree")
    void theStatedDefinitionHasTheAxiomTree() {
        ViewCalculator view = Calculators.View.Default();
        LogicCoordinateRecord logic = view.viewCoordinateRecord().logicCoordinate();
        assertEquals(KernelPattern.EL_PLUS_PLUS_STATED_AXIOMS_PATTERN.nid(), logic.statedAxiomsPatternNid(),
                "the default view names the EL++ stated axioms pattern");

        Optional<KlDiTreeEditorFieldFactory> editor =
                KlDiTreeEditorFields.forPattern(logic.statedAxiomsPatternNid(), view);
        assertTrue(editor.isPresent(), "the stated definition has an editor");
        // By name: the factory's package is not exported, so a test outside the module cannot name its class.
        assertEquals("dev.ikm.komet.kview.klauthoring.editable.ditreefield.KlStatedAxiomDiTreeFieldFactory",
                editor.get().getClass().getName());
    }

    @Test
    @DisplayName("A tree of a pattern no editor is provided for is drawn read-only")
    void anotherTreeHasNoEditor() {
        ViewCalculator view = Calculators.View.Default();
        LogicCoordinateRecord logic = view.viewCoordinateRecord().logicCoordinate();
        assertNotEquals(logic.statedAxiomsPatternNid(), logic.inferredAxiomsPatternNid());

        assertTrue(KlDiTreeEditorFields.forPattern(logic.inferredAxiomsPatternNid(), view).isEmpty(),
                "the inferred definition is never edited");
        assertTrue(KlDiTreeEditorFields.forPattern(KernelPattern.DESCRIPTION_PATTERN.nid(), view).isEmpty(),
                "a pattern with no tree editor has none");
    }
}
