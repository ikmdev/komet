package dev.ikm.komet.kview.klfields;

import dev.ikm.komet.kview.klauthoring.editable.ditreefield.KlStatedAxiomDiTreeFieldFactory;
import dev.ikm.tinkar.common.service.PluggableService;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Finds the editor of a tree field by the pattern of its semantic
 * (IKE-Network/ike-issues#1445). The stated definition's axiom tree is the first editor; the
 * others are the {@link KlDiTreeEditorFieldFactory} services that plugins provide, in the order
 * they load. A pattern that no factory edits has no editor, and its tree is drawn read-only.
 */
public final class KlDiTreeEditorFields {

    private static volatile List<KlDiTreeEditorFieldFactory> factories;

    private KlDiTreeEditorFields() {
    }

    /**
     * The editor of the tree field of a pattern.
     *
     * @param patternNid     the pattern of the semantic whose tree field is shown
     * @param viewCalculator the view the field is shown under
     * @return the factory that makes the editor, or empty when the tree is drawn read-only
     */
    public static Optional<KlDiTreeEditorFieldFactory> forPattern(long patternNid, ViewCalculator viewCalculator) {
        for (KlDiTreeEditorFieldFactory factory : factories()) {
            if (factory.editsPattern(patternNid, viewCalculator)) {
                return Optional.of(factory);
            }
        }
        return Optional.empty();
    }

    /** The stated definition's editor, then the editors plugins provide. Loaded once. */
    private static List<KlDiTreeEditorFieldFactory> factories() {
        List<KlDiTreeEditorFieldFactory> found = factories;
        if (found == null) {
            synchronized (KlDiTreeEditorFields.class) {
                found = factories;
                if (found == null) {
                    List<KlDiTreeEditorFieldFactory> loaded = new ArrayList<>();
                    loaded.add(new KlStatedAxiomDiTreeFieldFactory());
                    PluggableService.load(KlDiTreeEditorFieldFactory.class).forEach(loaded::add);
                    found = List.copyOf(loaded);
                    factories = found;
                }
            }
        }
        return found;
    }
}
