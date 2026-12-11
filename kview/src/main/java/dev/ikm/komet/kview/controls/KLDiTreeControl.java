package dev.ikm.komet.kview.controls;

import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.LongProperty;
import dev.ikm.komet.kview.controls.skin.KLDiTreeControlSkin;
import dev.ikm.tinkar.entity.graph.DiTreeEntity;
import dev.ikm.tinkar.entity.graph.EntityVertex;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.control.Skin;
import javafx.util.Subscription;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * <p>KLDiTreeControl is the editable counterpart of {@link KLReadOnlyDiTreeControl}: it renders a
 * {@link DiTreeEntity} logical definition as the same axiom tree, and additionally lets the user
 * edit it in place:</p>
 *
 * <ul>
 *     <li>clicking a concept chip swaps it for an inline {@link KLComponentControl} search slot —
 *     picking a concept replaces the is-a, role type or role restriction;</li>
 *     <li>clause headers (sets, role groups) reveal an add button on hover and offer a structure
 *     context menu: add is-a / role / role group, change the set type, remove the axiom;</li>
 *     <li>new content mounts as template rows of empty search slots and is only applied to the
 *     definition once the required concepts are picked;</li>
 *     <li>an add-set affordance below the tree starts a definition from scratch when the field has
 *     no value yet.</li>
 * </ul>
 *
 * <p>Every edit produces a new {@link DiTreeEntity} in {@link #valueProperty()}; the owning field
 * binds that bidirectionally to the semantic's editable field value, so persistence follows the
 * standard save/commit flow of the hosting window.</p>
 *
 * <p>The control stays view-agnostic: inline search slots are produced by the
 * {@link #componentSlotFactoryProperty()}, which the owning field supplies with fully wired
 * {@link KLComponentControl} instances (see {@code KLDiTreeControlFactory}).</p>
 */
public class KLDiTreeControl extends KLReadOnlyDiTreeControl {

    public KLDiTreeControl() {
        getStyleClass().add("ditree-control");
        // on the scene, at most once per scene (see ControlSceneStylesheets)
        String stylesheet = KLDiTreeControl.class.getResource("ditree-control.css").toExternalForm();
        sceneProperty().subscribe(scene -> ControlSceneStylesheets.ensure(scene, stylesheet));
        skinProperty().subscribe(skin -> {
            chipSearchOfSkin.unsubscribe();
            if (skin instanceof KLDiTreeControlSkin editing) {
                chipSearchOfSkin = editing.chipSearchOpenProperty().subscribe(this::chipSearchIs);
            } else {
                chipSearchOfSkin = Subscription.EMPTY;
                chipSearchIs(false);
            }
        });
    }

    // -- rule actions provider
    /**
     * Provides the structure actions for a clause vertex, sourced from the axiom rules engine —
     * the same rules that drive the classic axiom control's context menu. A null vertex stands
     * for the definition root (also when no definition exists yet). Wired by the owning field;
     * while unset the skin falls back to its built-in action catalog.
     */
    private final ObjectProperty<Function<EntityVertex, List<AxiomRuleAction>>> ruleActionsProvider = new SimpleObjectProperty<>(this, "ruleActionsProvider");
    public final Function<EntityVertex, List<AxiomRuleAction>> getRuleActionsProvider() { return ruleActionsProvider.get(); }
    public final ObjectProperty<Function<EntityVertex, List<AxiomRuleAction>>> ruleActionsProviderProperty() { return ruleActionsProvider; }
    public final void setRuleActionsProvider(Function<EntityVertex, List<AxiomRuleAction>> provider) { ruleActionsProvider.set(provider); }

    // -- property set seed nids
    /**
     * The initial property concept a newly added property set is seeded with (the classic axiom
     * control seeds SNOMED's "Concept model object attribute"). Resolved by the owning factory;
     * while unset (zero) the add-property-set items are disabled.
     */
    private final LongProperty propertySetSeedNid = new SimpleLongProperty(this, "propertySetSeedNid");
    public final long getPropertySetSeedNid() { return propertySetSeedNid.get(); }
    public final LongProperty propertySetSeedNidProperty() { return propertySetSeedNid; }
    public final void setPropertySetSeedNid(long nid) { propertySetSeedNid.set(nid); }

    /**
     * The initial property concept a newly added data or interval property set is seeded with
     * (the classic axiom control seeds SNOMED's "Concept model data attribute"). Resolved by the
     * owning factory; while unset (zero) the corresponding add items are disabled.
     */
    private final LongProperty dataPropertySetSeedNid = new SimpleLongProperty(this, "dataPropertySetSeedNid");
    public final long getDataPropertySetSeedNid() { return dataPropertySetSeedNid.get(); }
    public final LongProperty dataPropertySetSeedNidProperty() { return dataPropertySetSeedNid; }
    public final void setDataPropertySetSeedNid(long nid) { dataPropertySetSeedNid.set(nid); }

    // -- component slot factory
    /**
     * Produces a fully wired {@link KLComponentControl} (type-ahead completer, name renderer,
     * suggestion cells) each time the skin needs an inline search slot. Until this is set the
     * control renders read-only.
     */
    private final ObjectProperty<Supplier<KLComponentControl>> componentSlotFactory =
            new SimpleObjectProperty<>(this, "componentSlotFactory");
    public final Supplier<KLComponentControl> getComponentSlotFactory() { return componentSlotFactory.get(); }
    public final ObjectProperty<Supplier<KLComponentControl>> componentSlotFactoryProperty() { return componentSlotFactory; }
    public final void setComponentSlotFactory(Supplier<KLComponentControl> factory) { componentSlotFactory.set(factory); }

    // -- chip search open
    /**
     * True while a chip's search is open in place of the chip: a replacement begun and not made.
     * Nothing of the value has changed, and the chip comes back when the search is closed
     * ({@link #closeChipSearch()}), by its own ✕, by Escape, by the cursor leaving it, or by
     * {@link #undo()}, which closes it before it takes back an applied edit. A host that draws its
     * own Undo reads {@link #canUndo()} again when this changes.
     */
    private final ReadOnlyBooleanWrapper chipSearchOpen = new ReadOnlyBooleanWrapper(this, "chipSearchOpen");
    private Subscription chipSearchOfSkin = Subscription.EMPTY;
    public final ReadOnlyBooleanProperty chipSearchOpenProperty() { return chipSearchOpen.getReadOnlyProperty(); }
    public final boolean isChipSearchOpen() { return chipSearchOpen.get(); }

    /**
     * Follows the skin. The value is read as soon as it is set, so the next change is told as well
     * to a listener that hears only that the value changed and reads {@link #canUndo()}, not this.
     */
    private void chipSearchIs(boolean open) {
        chipSearchOpen.set(open);
        chipSearchOpen.get();
    }

    /**
     * Closes the search open in place of a chip and puts the chip back; the value is as it was.
     *
     * @return true when a search was open
     */
    public boolean closeChipSearch() {
        KLDiTreeControlSkin skin = editingSkin();
        return skin != null && skin.closeChipSearch();
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new KLDiTreeControlSkin(this);
    }

    /*=========================================================================*
     *                                                                         *
     * Structural edits and undo (delegating to the editing skin)              *
     *                                                                         *
     *=========================================================================*/

    private KLDiTreeControlSkin editingSkin() {
        return getSkin() instanceof KLDiTreeControlSkin skin ? skin : null;
    }

    /**
     * Whether an axiom can move into a clause (a set or role group) under the admission rules of this
     * control's skin; see {@link KLDiTreeControlSkin#canMove(EntityVertex, EntityVertex, DiTreeEntity)}.
     *
     * @param child  a vertex of the current value
     * @param clause a clause vertex of the current value
     * @return true when the move is legal; false as well before the skin exists
     */
    public boolean canMove(EntityVertex child, EntityVertex clause) {
        KLDiTreeControlSkin skin = editingSkin();
        return skin != null && skin.canMove(child, clause, getValue());
    }

    /**
     * Moves an axiom, with its subtree, into a clause — the edit a drop of its move handle
     * applies. The axiom keeps its vertex identity.
     *
     * @param child  a vertex of the current value
     * @param clause a clause vertex of the current value
     * @return true when the move was legal and applied
     */
    public boolean moveVertex(EntityVertex child, EntityVertex clause) {
        KLDiTreeControlSkin skin = editingSkin();
        return skin != null && skin.moveVertex(child, clause);
    }

    /**
     * Takes back the last step: a chip's search still open is closed and its chip put back; with
     * none open, the last applied edit is undone.
     *
     * @return true when a search was closed or an edit was undone
     */
    public boolean undo() {
        KLDiTreeControlSkin skin = editingSkin();
        return skin != null && skin.undo();
    }

    /** @return true when the last undone edit was re-applied */
    public boolean redo() {
        KLDiTreeControlSkin skin = editingSkin();
        return skin != null && skin.redo();
    }

    /** @return true when a chip's search is open, or there is an applied edit to undo */
    public boolean canUndo() {
        KLDiTreeControlSkin skin = editingSkin();
        return skin != null && skin.canUndo();
    }

    /** @return true when there is an undone edit to redo */
    public boolean canRedo() {
        KLDiTreeControlSkin skin = editingSkin();
        return skin != null && skin.canRedo();
    }
}