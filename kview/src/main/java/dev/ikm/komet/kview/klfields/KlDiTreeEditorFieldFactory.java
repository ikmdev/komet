package dev.ikm.komet.kview.klfields;

import dev.ikm.komet.framework.observable.ObservableField;
import dev.ikm.komet.framework.observable.ObservableStamp;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.layout.InlineEditSaver;
import dev.ikm.komet.layout.version.field.KlField;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.graph.DiTreeEntity;

/**
 * Makes the field that edits the tree of one pattern in the body of a window
 * (IKE-Network/ike-issues#1445; ike-lab-documents topic {@code dev-ditree-editor-skin-family}).
 * Each kind of tree has its own editor: the stated definition has the axiom tree, and a plugin
 * adds one for a pattern of its own, such as the concept set specification, by providing this service.
 * {@link KlDiTreeEditorFields} finds the factory for a pattern; a tree field of a pattern that no
 * factory edits is drawn read-only.
 *
 * <p>The parameters of {@link #create} are those the stated definition's field takes: the whole
 * {@link ViewProperties}, which a rules engine needs, and what saves an edit uncommitted for a
 * window that publishes.
 */
public interface KlDiTreeEditorFieldFactory {

    /**
     * Whether this factory edits the tree field of a pattern. The answer may depend on the view:
     * the stated definition's pattern is the one the view's logic coordinate names.
     *
     * @param patternNid     the pattern of the semantic whose tree field is shown
     * @param viewCalculator the view the field is shown under
     * @return true when {@link #create} makes the editor for a tree field of that pattern
     */
    boolean editsPattern(long patternNid, ViewCalculator viewCalculator);

    /**
     * Makes the field that edits a tree in the body of a window.
     *
     * @param observableField the tree field
     * @param viewProperties  the view the field is shown under
     * @param stamp4field     the stamp of the version shown
     * @param inlineEditSaver what applied edits are saved uncommitted through until the host
     *                        window publishes them; null to commit each applied edit right away
     * @return the field, whose node is the editor
     */
    KlField<DiTreeEntity> create(ObservableField<DiTreeEntity> observableField, ViewProperties viewProperties,
                                 ObservableStamp stamp4field, InlineEditSaver inlineEditSaver);
}
