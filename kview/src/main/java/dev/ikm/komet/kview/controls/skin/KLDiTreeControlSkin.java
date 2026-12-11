package dev.ikm.komet.kview.controls.skin;

import java.util.function.LongFunction;
import dev.ikm.komet.terms.KometConcept;
import dev.ikm.tinkar.common.id.Nid;

import dev.ikm.komet.framework.panel.axiom.ConcreteDomainOperators;
import dev.ikm.komet.framework.search.SearchPanelController;
import dev.ikm.komet.framework.search.SearchResultCell;
import dev.ikm.komet.kview.NodeUtils;
import dev.ikm.komet.kview.controls.AxiomRuleAction;
import dev.ikm.komet.kview.controls.ComponentItemNode;
import dev.ikm.komet.kview.controls.ComponentItemNodeFactory;
import dev.ikm.komet.kview.controls.KLComponentControl;
import dev.ikm.komet.kview.controls.KLDiTreeControl;
import dev.ikm.komet.kview.controls.KometIcon;
import dev.ikm.komet.kview.mvvm.model.DragAndDropInfo;
import dev.ikm.tinkar.common.id.PublicId;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.coordinate.stamp.calculator.LatestVersionSearchResult;
import dev.ikm.tinkar.entity.EntityService;
import dev.ikm.tinkar.entity.graph.DiTreeEntity;
import dev.ikm.tinkar.entity.graph.EntityVertex;
import dev.ikm.tinkar.entity.graph.adaptor.axiom.LogicalAxiom;
import dev.ikm.tinkar.entity.graph.adaptor.axiom.LogicalExpression;
import dev.ikm.tinkar.entity.graph.adaptor.axiom.LogicalExpressionBuilder;
import dev.ikm.tinkar.terms.EntityFacade;
import dev.ikm.tinkar.terms.*;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.css.PseudoClass;
import javafx.event.EventHandler;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TreeCell;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.InputEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.Subscription;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.IntFunction;
import java.util.function.UnaryOperator;

import static dev.ikm.komet.framework.dnd.KometClipboard.COMPONENT_DRAG_FORMAT;
import static dev.ikm.komet.framework.dnd.KometClipboard.decodePublicId;
import static dev.ikm.komet.kview.controls.KLConceptNavigatorTreeCell.CONCEPT_NAVIGATOR_DRAG_FORMAT;
import static dev.ikm.komet.terms.KometConcept.BLANK_CONCEPT;

/**
 * <p>Skin for {@link KLDiTreeControl}: renders the axiom tree exactly like
 * {@link KLReadOnlyDiTreeControlSkin} and mounts the editing interactions on top of it.</p>
 *
 * <ul>
 *     <li><b>Inline concept edit</b> — clicking a chip swaps it in place for a
 *     {@link KLComponentControl} search slot; picking a concept applies the corresponding
 *     replacement ({@code updateConceptReference} / {@code updateRoleType}). The open search is a
 *     replacement begun and not made: nothing of the value has changed, the empty search says
 *     which concept it replaces, and one search is open at a time. The chip comes back by the ✕
 *     drawn beside the search for as long as it is open, by Esc, by the cursor leaving the search
 *     for another place in the window, by a press elsewhere in the tree, and by Undo, which closes
 *     the search before it takes back an applied edit. Is-a chips additionally contribute a
 *     "Remove axiom" item to their component context menu.</li>
 *     <li><b>Inline interval edit</b> — an interval role's bounds are number-only inline editors
 *     (the lower bound is never allowed to exceed the upper bound), and clicking a bound's
 *     bracket immediately flips it between open and closed; its row menu mirrors the classic
 *     axiom control's interval menu: choose the role type and unit of measure (inline chip
 *     edits), set each bound, toggle each bound open/closed.</li>
 *     <li><b>Inline feature edit</b> — a feature's literal is an inline editor typed by the
 *     current value (booleans flip on click), and clicking the comparison symbol pops the
 *     concrete domain operator chooser; its row menu mirrors the classic axiom control's feature
 *     menu: choose the concrete role type (inline chip edit), choose the comparison, set the
 *     value.</li>
 *     <li><b>Structure edits</b> — clause headers reveal a + button on hover (add items for that
 *     node type) and offer the full structure menu on right-click, including changing the set type
 *     and removing the axiom; role rows offer "Remove axiom" on right-click.</li>
 *     <li><b>New content</b> — add actions mount template rows of empty search slots into the
 *     clause; the definition is only transformed once the template's required concepts are picked,
 *     mirroring {@code AxiomFocusedRules}' constraints (a single necessary set). An add-set
 *     affordance below the tree starts a definition from scratch.</li>
 *     <li><b>Structural move</b> — every leaf row and every role group carries a move handle
 *     (revealed on hover); dragging it onto a set or role group re-parents the axiom there.
 *     Whether a clause takes the axiom is decided by
 *     {@link #admitsChild(EntityVertex, EntityVertex, DiTreeEntity)} while the drag is over it,
 *     so an illegal drop is refused at the drop point rather than reverted. A moved axiom keeps
 *     its vertex identity; a role group emptied by the move goes with it.</li>
 *     <li><b>Undo and redo</b> — every applied edit is recorded; Shortcut+Z undoes, Shift+Shortcut+Z
 *     (or Shortcut+Y) redoes. A change of the value from outside the control (another writer,
 *     a refresh from the store that is not the same tree) clears the history.</li>
 * </ul>
 *
 * <p>Every applied edit rebuilds a new {@link DiTreeEntity} through
 * {@link LogicalExpressionBuilder} — the same transformation API the classic axiom rule actions
 * use — and sets it as the control's value, which re-renders the tree and propagates to the bound
 * editable field.</p>
 */
public class KLDiTreeControlSkin extends KLReadOnlyDiTreeControlSkin {

    /**
     * @param control The control for which this Skin should attach to.
     */
    public KLDiTreeControlSkin(KLDiTreeControl control) {
        super(control);
        NodeUtils.setShowing(readOnlyIndicator, false);
        control.componentSlotFactoryProperty().subscribe(() -> rebuildTree(control.getValue()));
        installStructuralMove();
        installUndo(control);
        installChipSearch(control);
    }

    @Override
    public void dispose() {
        if (sceneOfPresses != null) {
            sceneOfPresses.unsubscribe();
        }
        if (getSkinnable() != null) {
            watchPresses(getSkinnable().getScene(), null);
        }
        super.dispose();
    }

    /** A rebuild draws every chip anew: a search that stood in place of one went with the old rows. */
    @Override
    protected void afterRebuild(DiTreeEntity tree) {
        super.afterRebuild(tree);
        chipSearch = null;
        // Null while the parent's constructor renders for the first time.
        if (chipSearchOpen != null) {
            chipSearchOpen.set(false);
        }
    }

    protected KLDiTreeControl control() {
        return (KLDiTreeControl) getSkinnable();
    }

    protected boolean isEditable() {
        return control().getComponentSlotFactory() != null && getSkinnable().getComponentItemResolver() != null;
    }

    /*=========================================================================*
     *                                                                         *
     * Rendering hooks                                                         *
     *                                                                         *
     *=========================================================================*/

    /** Chip-node property keys carrying the vertex and editing role, for the leaf row menus. */
    private static final String CHIP_VERTEX = "ditree-chip-vertex";
    private static final String CHIP_KIND = "ditree-chip-kind";

    @Override
    protected Node createChipNode(EntityVertex vertex, long conceptNid, ChipKind kind) {
        Node chip = super.createChipNode(vertex, conceptNid, kind);
        if (!isEditable()) {
            return chip;
        }
        chip.getProperties().put(CHIP_VERTEX, vertex);
        chip.getProperties().put(CHIP_KIND, kind);
        if (chip instanceof ComponentItemNode itemNode) {
            itemNode.setContextMenuItemsSupplier(() -> chipMenuItems(itemNode, vertex, kind));
            itemNode.setShowDiscardButtonOnHover(true);
            itemNode.setOnDiscardAction(() -> startChipEdit(itemNode, vertex, kind));
        }
        chip.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 1 && e.isStillSincePress()) {
                startChipEdit(chip, vertex, kind);
                e.consume();
            }
        });
        setupChipDrop(chip, vertex, kind);
        return chip;
    }

    /*=========================================================================*
     *                                                                         *
     * Drop-to-replace on chips                                                *
     *                                                                         *
     *=========================================================================*/

    private static final PseudoClass DROP_TARGET_PSEUDO_CLASS = PseudoClass.getPseudoClass("drop-target");

    /** The same message KLComponentControl's drop area shows in the properties bump-out. */
    private static final String DRAG_AND_DROP_TEXT = ResourceBundle
            .getBundle("dev.ikm.komet.kview.controls.component-control").getString("textfield.drag.text");

    /**
     * Makes a chip a drop target: dropping a concept from the navigators, search, or any other
     * component chip replaces the chip's concept — the same edit picking it in the inline search
     * slot applies.
     */
    protected void setupChipDrop(Node chip, EntityVertex vertex, ChipKind kind) {
        chip.setOnDragOver(event -> {
            if (event.getGestureSource() != chip && hasDroppableComponent(event)) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });
        chip.setOnDragEntered(event -> {
            if (event.getGestureSource() != chip && hasDroppableComponent(event)) {
                chip.pseudoClassStateChanged(DROP_TARGET_PSEUDO_CLASS, true);
                if (chip instanceof ComponentItemNode itemNode) {
                    itemNode.setDropHintText(DRAG_AND_DROP_TEXT);
                }
            }
            event.consume();
        });
        chip.setOnDragExited(event -> {
            chip.pseudoClassStateChanged(DROP_TARGET_PSEUDO_CLASS, false);
            if (chip instanceof ComponentItemNode itemNode) {
                itemNode.setDropHintText(null);
            }
            event.consume();
        });
        chip.setOnDragDropped(event -> {
            long nid = extractDroppedNid(event);
            if (!Nid.isNone(nid)) {
                applyChipEdit(vertex, kind, nid);
                event.setDropCompleted(true);
            }
            event.consume();
        });
    }

    protected boolean hasDroppableComponent(DragEvent event) {
        return event.getDragboard().hasContent(COMPONENT_DRAG_FORMAT)
                || event.getDragboard().hasContent(CONCEPT_NAVIGATOR_DRAG_FORMAT)
                || (event.getGestureSource() instanceof Node source && source.getUserData() instanceof DragAndDropInfo)
                || event.getGestureSource() instanceof TreeCell
                || event.getGestureSource() instanceof SearchResultCell;
    }

    /**
     * Extracts the dropped component's nid from the drag sources the component controls accept
     * (see {@code KLComponentControlSkin}): the component drag format, the next-gen concept
     * navigator format, next-gen search/pattern navigator {@link DragAndDropInfo}, and the
     * classic navigator and search cells. Returns {@link Integer#MIN_VALUE} when the drag carries
     * no usable component.
     */
    protected long extractDroppedNid(DragEvent event) {
        Dragboard dragboard = event.getDragboard();
        if (dragboard.hasContent(COMPONENT_DRAG_FORMAT)) {
            PublicId publicId = decodePublicId((String) dragboard.getContent(COMPONENT_DRAG_FORMAT));
            return EntityService.get().nidForPublicId(publicId);
        }
        if (dragboard.hasContent(CONCEPT_NAVIGATOR_DRAG_FORMAT)) {
            List<?> list = (List<?>) dragboard.getContent(CONCEPT_NAVIGATOR_DRAG_FORMAT);
            Object first = list.isEmpty() ? null : list.getFirst();
            if (first instanceof List<?> firstList && !firstList.isEmpty()) {
                // A multi-concept drag replaces with its first concept.
                first = firstList.getFirst();
            }
            if (first instanceof UUID[] uuids) {
                return EntityService.get().nidForPublicId(PublicIds.of(uuids));
            }
        }
        if (event.getGestureSource() instanceof Node source
                && source.getUserData() instanceof DragAndDropInfo dropInfo
                && dropInfo.publicId() != null) {
            return EntityService.get().nidForPublicId(dropInfo.publicId());
        }
        if (event.getGestureSource() instanceof TreeCell<?> treeCell
                && treeCell.getTreeItem() != null
                && treeCell.getTreeItem().getValue() instanceof EntityFacade entityFacade) {
            return entityFacade.nid();
        }
        if (event.getGestureSource() instanceof SearchResultCell searchResultCell
                && searchResultCell.getTreeItem() != null) {
            Object value = searchResultCell.getTreeItem().getValue();
            if (value instanceof SearchPanelController.NidTextRecord nidTextRecord) {
                return nidTextRecord.nid();
            }
            if (value instanceof LatestVersionSearchResult latestVersionSearchResult) {
                return latestVersionSearchResult.latestVersion().get().nid();
            }
        }
        return Integer.MIN_VALUE;
    }

    /**
     * The chip's contribution to its component context menu — the classic axiom control's actions
     * for the leaf the chip represents. A restriction or unit chip offers no removal: removing its
     * vertex alone would leave the role without a restriction (or the interval without a unit);
     * the whole role is removed instead (row menu, or the type chip whose vertex is the role
     * itself).
     */
    private List<MenuItem> chipMenuItems(Node chip, EntityVertex vertex, ChipKind kind) {
        return switch (kind) {
            case CONCEPT_REFERENCE -> List.of(
                    createMenuItem("Choose replacement is-a", KometIcon.IconValue.PENCIL,
                            e -> startChipEdit(chip, vertex, kind)),
                    createMenuItem("Remove axiom", KometIcon.IconValue.TRASH, e -> removeVertex(vertex)));
            case ROLE_TYPE -> List.of(
                    createMenuItem("Choose role type", KometIcon.IconValue.PENCIL,
                            e -> startChipEdit(chip, vertex, kind)),
                    createMenuItem("Remove axiom", KometIcon.IconValue.TRASH, e -> removeVertex(vertex)));
            case ROLE_RESTRICTION -> List.of(
                    createMenuItem("Choose role restriction", KometIcon.IconValue.PENCIL,
                            e -> startChipEdit(chip, vertex, kind)));
            case INTERVAL_ROLE_TYPE -> List.of(
                    createMenuItem("Choose interval role type", KometIcon.IconValue.PENCIL,
                            e -> startChipEdit(chip, vertex, kind)),
                    createMenuItem("Remove axiom", KometIcon.IconValue.TRASH, e -> removeVertex(vertex)));
            case INTERVAL_UNIT -> List.of(
                    createMenuItem("Choose unit of measure", KometIcon.IconValue.PENCIL,
                            e -> startChipEdit(chip, vertex, kind)));
            case FEATURE_TYPE -> List.of(
                    createMenuItem("Choose concrete role type", KometIcon.IconValue.PENCIL,
                            e -> startChipEdit(chip, vertex, kind)),
                    createMenuItem("Remove axiom", KometIcon.IconValue.TRASH, e -> removeVertex(vertex)));
        };
    }

    @Override
    protected void decorateClauseHeader(HBox header, VBox childrenBox, EntityVertex vertex) {
        if (!isEditable()) {
            return;
        }
        long meaning = vertex.getMeaningNid();
        boolean isSet = meaning == KernelConcept.NECESSARY_SET.nid()
                || meaning == KernelConcept.SUFFICIENT_SET.nid()
                || meaning == KernelConcept.INCLUSION_SET.nid();
        boolean isRoleGroup = meaning == KernelConcept.ROLE.nid();
        if (!isSet && !isRoleGroup) {
            // Property sets, features, … have no add items of their own; the rules engine
            // supplies their actions (set value, choose feature type, …) plus removal —
            // mirroring AxiomFocusedRules' per-node-type rules.
            header.setOnContextMenuRequested(e -> {
                if (e.getTarget() instanceof Node target && isInsideChip(target, header)) {
                    return;
                }
                buildFallbackClauseMenu(vertex).show(header, e.getScreenX(), e.getScreenY());
                e.consume();
            });
            return;
        }

        markMoveTarget(header, childrenBox, vertex);
        if (isRoleGroup) {
            header.getChildren().add(0, createMoveHandle(header::getParent, vertex));
        }

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        StackPane addButton = createAddButton();
        header.getChildren().addAll(spacer, addButton);

        addButton.setOnMouseClicked(e -> {
            buildClauseMenu(vertex, childrenBox).show(addButton, Side.BOTTOM, 0, 2);
            e.consume();
        });
        header.setOnContextMenuRequested(e -> {
            if (e.getTarget() instanceof Node target && isInsideChip(target, header)) {
                return;
            }
            buildClauseMenu(vertex, childrenBox).show(header, e.getScreenX(), e.getScreenY());
            e.consume();
        });
    }

    @Override
    protected void decorateRootHeader(HBox header, VBox childrenBox) {
        if (!isEditable()) {
            return;
        }
        StackPane addButton = createAddButton();
        header.getChildren().add(addButton);

        addButton.setOnMouseClicked(e -> {
            buildRootMenu(childrenBox).show(addButton, Side.BOTTOM, 0, 2);
            e.consume();
        });
        header.setOnContextMenuRequested(e -> {
            if (e.getTarget() instanceof Node target && isInsideChip(target, header)) {
                return;
            }
            buildRootMenu(childrenBox).show(header, e.getScreenX(), e.getScreenY());
            e.consume();
        });
    }

    @Override
    protected boolean renderEmptyDefinition() {
        // An empty definition still shows the root row, so the user can build from scratch.
        return isEditable() && getSkinnable().getRootConceptNid() != 0;
    }

    /**
     * Builds the structure menu of the root row: which sets can be added to the definition. The
     * catalog comes from the rules engine when the provider is wired
     * ({@code AxiomFocusedRules.axiomIsDefinitionRoot} decides the legal items); the built-in
     * catalog below is the fallback.
     */
    private ContextMenu buildRootMenu(VBox childrenBox) {
        List<AxiomRuleAction> ruleActions = getRuleActions(null);
        if (ruleActions != null) {
            ContextMenu menu = newMenu();
            for (AxiomRuleAction ruleAction : ruleActions) {
                menu.getItems().add(rootMenuItem(ruleAction, childrenBox));
            }
            return menu;
        }
        ContextMenu menu = newMenu();
        MenuItem necessary = createMenuItem("Add necessary set", KometIcon.IconValue.PLUS,
                e -> addSetTemplate(childrenBox, true));
        DiTreeEntity current = getSkinnable().getValue();
        // Mirrors AxiomFocusedRules: only one necessary set is allowed per definition.
        necessary.setDisable(current != null && current.containsVertexWithMeaning(KernelConcept.NECESSARY_SET));
        menu.getItems().add(necessary);
        menu.getItems().add(createMenuItem("Add sufficient set", KometIcon.IconValue.PLUS,
                e -> addSetTemplate(childrenBox, false)));

        MenuItem propertySet = createMenuItem("Add property set", KometIcon.IconValue.PLUS,
                e -> transform(builder -> builder.PropertySet(builder.And(
                        builder.ConceptAxiom(control().getPropertySetSeedNid())))));
        propertySet.setDisable(control().getPropertySetSeedNid() == 0);
        menu.getItems().add(propertySet);
        MenuItem dataPropertySet = createMenuItem("Add data property set", KometIcon.IconValue.PLUS,
                e -> transform(builder -> builder.DataPropertySet(builder.And(
                        builder.ConceptAxiom(control().getDataPropertySetSeedNid())))));
        dataPropertySet.setDisable(control().getDataPropertySetSeedNid() == 0);
        menu.getItems().add(dataPropertySet);
        MenuItem intervalPropertySet = createMenuItem("Add interval property set", KometIcon.IconValue.PLUS,
                e -> transform(builder -> builder.IntervalPropertySet(builder.And(
                        builder.ConceptAxiom(control().getDataPropertySetSeedNid())))));
        intervalPropertySet.setDisable(control().getDataPropertySetSeedNid() == 0);
        menu.getItems().add(intervalPropertySet);
        return menu;
    }

    /**
     * Maps one engine-generated root action to its menu item: the set adds use the inline
     * templates, the property-set adds use the seeded value-flow transforms, anything else runs
     * the engine action itself.
     */
    private MenuItem rootMenuItem(AxiomRuleAction ruleAction, VBox childrenBox) {
        if (ruleAction instanceof AxiomRuleAction.Command command) {
            return switch (command.id()) {
                case "AddNecessarySet" -> createMenuItem(command.text(), KometIcon.IconValue.PLUS,
                        e -> addSetTemplate(childrenBox, true));
                case "AddSufficientSet" -> createMenuItem(command.text(), KometIcon.IconValue.PLUS,
                        e -> addSetTemplate(childrenBox, false));
                case "AddPropertySet" -> control().getPropertySetSeedNid() == 0
                        ? engineMenuItem(command)
                        : createMenuItem(command.text(), KometIcon.IconValue.PLUS,
                                e -> transform(builder -> builder.PropertySet(builder.And(
                                        builder.ConceptAxiom(control().getPropertySetSeedNid())))));
                case "AddDataPropertySet" -> control().getDataPropertySetSeedNid() == 0
                        ? engineMenuItem(command)
                        : createMenuItem(command.text(), KometIcon.IconValue.PLUS,
                                e -> transform(builder -> builder.DataPropertySet(builder.And(
                                        builder.ConceptAxiom(control().getDataPropertySetSeedNid())))));
                case "AddIntervalPropertySet" -> control().getDataPropertySetSeedNid() == 0
                        ? engineMenuItem(command)
                        : createMenuItem(command.text(), KometIcon.IconValue.PLUS,
                                e -> transform(builder -> builder.IntervalPropertySet(builder.And(
                                        builder.ConceptAxiom(control().getDataPropertySetSeedNid())))));
                default -> engineMenuItem(command);
            };
        }
        return ((AxiomRuleAction.Submenu) ruleAction).menu();
    }

    /**
     * Maps one engine-generated clause action (sets, role groups) to its menu item: known adds and
     * the set-type change use the inline templates and value-flow transforms, anything else runs
     * the engine action itself.
     */
    private MenuItem clauseMenuItem(AxiomRuleAction ruleAction, EntityVertex vertex, VBox childrenBox) {
        if (ruleAction instanceof AxiomRuleAction.Command command) {
            return switch (command.id()) {
                case "AddIsA" -> createMenuItem(command.text(), KometIcon.IconValue.PLUS,
                        e -> addIsATemplate(childrenBox, vertex));
                case "AddSomeRole" -> createMenuItem(command.text(), KometIcon.IconValue.PLUS,
                        e -> addRoleTemplate(childrenBox, vertex));
                case "AddRoleGroup" -> createMenuItem(command.text(), KometIcon.IconValue.PLUS,
                        e -> addRoleGroupTemplate(childrenBox, vertex));
                case "AddIntervalRole" -> createMenuItem(command.text(), KometIcon.IconValue.PLUS,
                        e -> addIntervalRole(vertex));
                case "AddFeature" -> createMenuItem(command.text(), KometIcon.IconValue.PLUS,
                        e -> addConcreteRole(vertex));
                case "ChangeSetType" -> createMenuItem(command.text(), KometIcon.IconValue.PENCIL,
                        e -> changeSetType(vertex, command.text().contains("necessary")
                                ? KernelConcept.NECESSARY_SET : KernelConcept.SUFFICIENT_SET));
                default -> defaultMenuItem(ruleAction, vertex);
            };
        }
        return ((AxiomRuleAction.Submenu) ruleAction).menu();
    }

    /**
     * The engine-sourced fallback-clause menu (property sets, features, interval roles, …):
     * removal maps to the value-flow transform, everything else runs as the engine generated it.
     */
    private ContextMenu buildFallbackClauseMenu(EntityVertex vertex) {
        ContextMenu menu = newMenu();
        List<AxiomRuleAction> ruleActions = getRuleActions(vertex);
        if (ruleActions == null) {
            menu.getItems().add(createMenuItem("Remove axiom", KometIcon.IconValue.TRASH,
                    e -> removeVertex(vertex)));
            return menu;
        }
        for (AxiomRuleAction ruleAction : ruleActions) {
            menu.getItems().add(defaultMenuItem(ruleAction, vertex));
        }
        return menu;
    }

    /**
     * The identity mapping every menu falls back to: removal becomes the value-flow transform,
     * unknown commands run the engine action, submenus mount unchanged.
     */
    private MenuItem defaultMenuItem(AxiomRuleAction ruleAction, EntityVertex vertex) {
        if (ruleAction instanceof AxiomRuleAction.Command command) {
            if ("RemoveAxiomAction".equals(command.id())) {
                return createMenuItem(command.text(), KometIcon.IconValue.TRASH, e -> removeVertex(vertex));
            }
            return engineMenuItem(command);
        }
        return ((AxiomRuleAction.Submenu) ruleAction).menu();
    }

    private MenuItem engineMenuItem(AxiomRuleAction.Command command) {
        return createMenuItem(command.text(), iconFor(command.id()), e -> command.run());
    }

    private KometIcon.IconValue iconFor(String actionId) {
        if (actionId.startsWith("Add")) {
            return KometIcon.IconValue.PLUS;
        }
        if (actionId.startsWith("Remove")) {
            return KometIcon.IconValue.TRASH;
        }
        return KometIcon.IconValue.PENCIL;
    }

    /**
     * The rules-engine-sourced actions for a vertex, obtained through the control's
     * {@link KLDiTreeControl#ruleActionsProviderProperty() rule actions provider}. Every menu
     * builder starts here: a non-null result drives the menu (the engine decides which actions
     * are present and their order), a null result means no provider is wired and the builder
     * falls back to its built-in action catalog.
     *
     * @param vertex the clause vertex the menu is for, or null for the definition root
     * @return the engine's actions for the vertex, or null when no provider is wired
     */
    private List<AxiomRuleAction> getRuleActions(EntityVertex vertex) {
        Function<EntityVertex, List<AxiomRuleAction>> provider = control().getRuleActionsProvider();
        return provider == null ? null : provider.apply(vertex);
    }

    /**
     * The hover-revealed + button of a header row. The plus glyph is a self-contained shape
     * (styled in ditree-control.css); space is always reserved and the button fades in on header
     * hover.
     */
    protected StackPane createAddButton() {
        Region plusIcon = new Region();
        plusIcon.getStyleClass().add("ditree-plus-icon");
        StackPane addButton = new StackPane(plusIcon);
        addButton.getStyleClass().add("ditree-add-button");
        return addButton;
    }

    @Override
    protected void decorateConceptRow(HBox row, EntityVertex vertex) {
        decorateLeafRow(row, vertex);
    }

    @Override
    protected void decorateRoleRow(HBox row, EntityVertex vertex) {
        if (!isEditable()) {
            return;
        }
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        row.getChildren().add(spacer);
        decorateLeafRow(row, vertex);
    }

    @Override
    protected void decorateIntervalRow(HBox row, EntityVertex vertex) {
        if (!isEditable()) {
            return;
        }
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        row.getChildren().add(spacer);
        decorateLeafRow(row, vertex);
    }

    /*=========================================================================*
     *                                                                         *
     * Inline interval bound edit                                              *
     *                                                                         *
     *=========================================================================*/

    /** Matches a complete decimal number — what a bound editor must hold to commit. */
    private static final String DECIMAL = "-?\\d+(\\.\\d+)?";
    /** Matches any prefix of a decimal number — what a bound editor may hold while typing. */
    private static final String DECIMAL_PREFIX = "-?\\d*(\\.\\d*)?";

    /**
     * The editable bounds of an interval row: each bracket is clickable and immediately flips its
     * bound between open and closed (the row menu offers the same toggles), the bound values are
     * inline editors that only accept numbers. Edits commit on Enter or when focus leaves the
     * pair, and only when both values are complete numbers with lower ≤ upper — anything else
     * restores the stored values. Esc restores the edited value.
     */
    @Override
    protected Node createIntervalBoundsNode(EntityVertex vertex) {
        if (!isEditable()) {
            return super.createIntervalBoundsNode(vertex);
        }
        boolean lowerOpen = vertex.propertyFast(KernelConcept.LOWER_BOUND_OPEN);
        boolean upperOpen = vertex.propertyFast(KernelConcept.UPPER_BOUND_OPEN);
        TextField lowerField = boundField(vertex, true);
        TextField upperField = boundField(vertex, false);
        Runnable commit = () -> commitIntervalBounds(vertex, lowerField, upperField);
        wireBoundCommit(lowerField, upperField, lowerField, commit);
        wireBoundCommit(lowerField, upperField, upperField, commit);

        HBox bounds = new HBox(
                bracketToggle(lowerOpen ? "(" : "[",
                        () -> toggleIntervalBoundOpen(vertex, lowerField, upperField, true)),
                lowerField, operator(","), upperField,
                bracketToggle(upperOpen ? ")" : "]",
                        () -> toggleIntervalBoundOpen(vertex, lowerField, upperField, false)));
        bounds.getStyleClass().add("ditree-interval-bounds");
        bounds.setAlignment(Pos.CENTER_LEFT);
        return bounds;
    }

    /** A bound's bracket, clickable to immediately flip that bound between open and closed. */
    private Label bracketToggle(String glyph, Runnable toggle) {
        Label bracket = operator(glyph);
        bracket.getStyleClass().add("ditree-bound-bracket");
        bracket.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                toggle.run();
                e.consume();
            }
        });
        return bracket;
    }

    private TextField boundField(EntityVertex vertex, boolean lower) {
        BigDecimal stored = vertex.propertyFast(
                lower ? KernelConcept.INTERVAL_LOWER_BOUND : KernelConcept.INTERVAL_UPPER_BOUND);
        TextField field = new TextField(stored.toPlainString());
        field.getStyleClass().addAll("ditree-bound-field", lower ? "lower" : "upper");
        field.setTextFormatter(new TextFormatter<>(change ->
                change.getControlNewText().matches(DECIMAL_PREFIX) ? change : null));
        field.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                field.setText(stored.toPlainString());
                e.consume();
            }
        });
        return field;
    }

    /**
     * Commits on Enter, and when focus has left both editors of the pair — so tabbing between the
     * two bounds does not commit a half-edited interval. The focus check is deferred a pulse: at
     * the moment one editor reports focus lost, the other may not have gained it yet. A commit
     * (or any other edit) rebuilds the tree and detaches the editors, which the scene check
     * recognizes — skipping the stale focus-lost notification of a replaced editor.
     */
    private void wireBoundCommit(TextField lowerField, TextField upperField, TextField field, Runnable commit) {
        field.setOnAction(e -> commit.run());
        field.focusedProperty().subscribe(focused -> {
            if (!focused) {
                Platform.runLater(() -> {
                    if (field.getScene() != null && !lowerField.isFocused() && !upperField.isFocused()) {
                        commit.run();
                    }
                });
            }
        });
    }

    /** The bound values an edit applies. */
    private record Bounds(BigDecimal lower, BigDecimal upper) {
    }

    /**
     * The bound values an edit should apply: the editors' texts when both are complete numbers
     * with lower ≤ upper — the lower bound is never allowed to exceed the upper bound — else the
     * stored values.
     */
    private Bounds boundsToApply(EntityVertex vertex, TextField lowerField, TextField upperField) {
        String lowerText = lowerField.getText();
        String upperText = upperField.getText();
        BigDecimal lower = lowerText.matches(DECIMAL) ? new BigDecimal(lowerText) : null;
        BigDecimal upper = upperText.matches(DECIMAL) ? new BigDecimal(upperText) : null;
        if (lower == null || upper == null || lower.compareTo(upper) > 0) {
            return new Bounds(vertex.propertyFast(KernelConcept.INTERVAL_LOWER_BOUND),
                    vertex.propertyFast(KernelConcept.INTERVAL_UPPER_BOUND));
        }
        return new Bounds(lower, upper);
    }

    /**
     * Applies the inline bound editors' values to the interval role; a rejected or unchanged edit
     * restores the editors to the stored values instead.
     */
    private void commitIntervalBounds(EntityVertex vertex, TextField lowerField, TextField upperField) {
        BigDecimal storedLower = vertex.propertyFast(KernelConcept.INTERVAL_LOWER_BOUND);
        BigDecimal storedUpper = vertex.propertyFast(KernelConcept.INTERVAL_UPPER_BOUND);
        Bounds bounds = boundsToApply(vertex, lowerField, upperField);
        if (bounds.lower().compareTo(storedLower) == 0 && bounds.upper().compareTo(storedUpper) == 0) {
            lowerField.setText(storedLower.toPlainString());
            upperField.setText(storedUpper.toPlainString());
            return;
        }
        boolean lowerOpen = vertex.propertyFast(KernelConcept.LOWER_BOUND_OPEN);
        boolean upperOpen = vertex.propertyFast(KernelConcept.UPPER_BOUND_OPEN);
        transform(builder -> builder.updateIntervalRoleValue(
                (LogicalAxiom.Atom.TypedAtom.IntervalRole) builder.get(vertex.vertexIndex()),
                bounds.lower(), lowerOpen, bounds.upper(), upperOpen));
    }

    /**
     * Toggles one bound of the interval between open and closed — the classic axiom control's
     * {@code ChangeIntervalBoundOpen} action as a value-flow transform. The editors' pending
     * values ride along in the same transform, so the rebuild the toggle triggers never discards
     * an uncommitted bound edit.
     */
    private void toggleIntervalBoundOpen(EntityVertex vertex, TextField lowerField, TextField upperField,
            boolean lower) {
        Bounds bounds = boundsToApply(vertex, lowerField, upperField);
        boolean lowerOpen = vertex.propertyFast(KernelConcept.LOWER_BOUND_OPEN);
        boolean upperOpen = vertex.propertyFast(KernelConcept.UPPER_BOUND_OPEN);
        boolean newLowerOpen = lower ? !lowerOpen : lowerOpen;
        boolean newUpperOpen = lower ? upperOpen : !upperOpen;
        transform(builder -> builder.updateIntervalRoleValue(
                (LogicalAxiom.Atom.TypedAtom.IntervalRole) builder.get(vertex.vertexIndex()),
                bounds.lower(), newLowerOpen, bounds.upper(), newUpperOpen));
    }

    private void toggleIntervalBoundOpen(HBox row, EntityVertex vertex, boolean lower) {
        toggleIntervalBoundOpen(vertex, boundFieldIn(row, true), boundFieldIn(row, false), lower);
    }

    private TextField boundFieldIn(HBox row, boolean lower) {
        return (TextField) row.lookup(".ditree-bound-field." + (lower ? "lower" : "upper"));
    }

    private void focusBoundField(HBox row, boolean lower) {
        TextField field = boundFieldIn(row, lower);
        field.requestFocus();
        field.selectAll();
    }

    /*=========================================================================*
     *                                                                         *
     * Inline feature (concrete role) edit                                     *
     *                                                                         *
     *=========================================================================*/

    @Override
    protected void decorateFeatureRow(HBox row, EntityVertex vertex) {
        if (!isEditable()) {
            return;
        }
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        row.getChildren().add(spacer);
        decorateLeafRow(row, vertex);
    }

    /**
     * The editable value of a feature row: the comparison symbol is clickable and pops the
     * concrete domain operator chooser (the classic control's "Choose comparison" menu), the
     * literal is an inline editor typed by the current value — a number-only editor for numeric
     * literals, free text for strings, and a click-to-flip toggle for booleans. Edits commit on
     * Enter or focus loss; a rejected edit restores the stored value. Esc restores the edited
     * value.
     */
    @Override
    protected Node createFeatureValueNode(EntityVertex vertex) {
        if (!isEditable()) {
            return super.createFeatureValueNode(vertex);
        }
        Object literal = vertex.propertyFast(KernelConcept.LITERAL_VALUE);
        Node literalNode = literal instanceof Boolean value
                ? booleanLiteralToggle(vertex, value)
                : literalField(vertex, literal);

        ConceptFacade operatorConcept = vertex.propertyFast(KernelConcept.CONCRETE_DOMAIN_OPERATOR);
        Label symbol = comparisonLabel(operatorConcept);
        symbol.getStyleClass().add("ditree-value-toggle");
        symbol.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                ContextMenu menu = newMenu();
                menu.getItems().addAll(comparisonItems(vertex, literalNode));
                menu.show(symbol, Side.BOTTOM, 0, 2);
                e.consume();
            }
        });

        HBox valueNode = new HBox(symbol, literalNode);
        valueNode.getStyleClass().add("ditree-feature-value");
        valueNode.setAlignment(Pos.CENTER_LEFT);
        return valueNode;
    }

    /**
     * One item per concrete domain operator — the classic control's
     * {@code ChooseConcreteOperatorMenu} — applying the chosen operator as a value-flow
     * transform. The literal editor's pending value rides along in the same transform, so the
     * rebuild the choice triggers never discards an uncommitted literal edit.
     */
    private List<MenuItem> comparisonItems(EntityVertex vertex, Node literalNode) {
        LongFunction<String> descriptionResolver = getSkinnable().getDescriptionResolver();
        return Arrays.stream(ConcreteDomainOperators.values())
                .map(op -> {
                    String name = descriptionResolver != null
                            ? descriptionResolver.apply(op.conceptRepresentation.nid())
                            : op.conceptRepresentation.description();
                    Label symbol = new Label(op.symbol);
                    symbol.getStyleClass().add("ditree-op-symbol");
                    MenuItem item = new MenuItem(name, symbol);
                    item.setOnAction(e -> {
                        Object literal = pendingLiteral(vertex, literalNode);
                        transform(builder -> {
                            LogicalAxiom.Atom.TypedAtom.Feature feature =
                                    (LogicalAxiom.Atom.TypedAtom.Feature) builder.get(vertex.vertexIndex());
                            builder.updateFeatureOperator(feature, op.conceptRepresentation);
                            builder.updateFeatureLiteralValue(feature, literal);
                        });
                    });
                    return item;
                })
                .toList();
    }

    /** A boolean literal, clickable to immediately flip between true and false. */
    private Label booleanLiteralToggle(EntityVertex vertex, boolean value) {
        Label toggle = literalLabel(String.valueOf(value));
        toggle.getStyleClass().addAll("ditree-literal-toggle", "ditree-value-toggle");
        toggle.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                transform(builder -> builder.updateFeatureLiteralValue(
                        (LogicalAxiom.Atom.TypedAtom.Feature) builder.get(vertex.vertexIndex()), !value));
                e.consume();
            }
        });
        return toggle;
    }

    /** The inline editor of a non-boolean literal, with input filtering per the literal's type. */
    private TextField literalField(EntityVertex vertex, Object stored) {
        TextField field = new TextField(String.valueOf(stored));
        field.getStyleClass().add("ditree-literal-field");
        String prefixPattern = switch (stored) {
            case Integer i -> "-?\\d*";
            case Float f -> DECIMAL_PREFIX;
            case BigDecimal d -> DECIMAL_PREFIX;
            default -> null;
        };
        if (prefixPattern != null) {
            field.setTextFormatter(new TextFormatter<>(change ->
                    change.getControlNewText().matches(prefixPattern) ? change : null));
        }
        field.setOnAction(e -> commitFeatureLiteral(vertex, field));
        field.focusedProperty().subscribe(focused -> {
            if (!focused && field.getScene() != null) {
                commitFeatureLiteral(vertex, field);
            }
        });
        field.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                field.setText(String.valueOf(stored));
                e.consume();
            }
        });
        return field;
    }

    /**
     * Applies the inline literal editor's value to the feature; a rejected or unchanged edit
     * restores the editor to the stored value instead.
     */
    private void commitFeatureLiteral(EntityVertex vertex, TextField field) {
        Object stored = vertex.propertyFast(KernelConcept.LITERAL_VALUE);
        Object parsed = parseLiteral(stored, field.getText());
        if (parsed == null || parsed.equals(stored)) {
            field.setText(String.valueOf(stored));
            return;
        }
        transform(builder -> builder.updateFeatureLiteralValue(
                (LogicalAxiom.Atom.TypedAtom.Feature) builder.get(vertex.vertexIndex()), parsed));
    }

    /**
     * The literal value an edit should apply: the editor's text when it parses as the stored
     * literal's type, else the stored value.
     */
    private Object pendingLiteral(EntityVertex vertex, Node literalNode) {
        Object stored = vertex.propertyFast(KernelConcept.LITERAL_VALUE);
        if (literalNode instanceof TextField field) {
            Object parsed = parseLiteral(stored, field.getText());
            if (parsed != null) {
                return parsed;
            }
        }
        return stored;
    }

    /** Parses the editor's text as the stored literal's type; null when it is not a complete value. */
    private Object parseLiteral(Object stored, String text) {
        return switch (stored) {
            case Integer i -> text.matches("-?\\d+") ? Integer.valueOf(text) : null;
            case Float f -> text.matches(DECIMAL) ? Float.valueOf(text) : null;
            case BigDecimal d -> text.matches(DECIMAL) ? new BigDecimal(text) : null;
            case String s -> text;
            default -> null;
        };
    }

    /**
     * The "Set value" submenu — the classic control's {@code SetValueMenu} without its input
     * dialogs: choosing a type converts the current literal to it in place (numbers and text
     * carry over where they parse; otherwise the type's zero value), and the value itself is
     * then edited inline in the row's literal editor. The editor's pending value is the
     * conversion source, so a typed-but-uncommitted value is not lost.
     */
    private Menu setValueMenu(EntityVertex vertex, Node literalNode) {
        Menu menu = new Menu("Set value");
        menu.getItems().addAll(
                setValueItem("Set Boolean", vertex, literalNode, Boolean::valueOf),
                setValueItem("Set Integer", vertex, literalNode,
                        text -> text.matches(DECIMAL) ? Integer.valueOf(new BigDecimal(text).intValue())
                                : Integer.valueOf(0)),
                setValueItem("Set Decimal", vertex, literalNode,
                        text -> text.matches(DECIMAL) ? new BigDecimal(text) : BigDecimal.ZERO),
                setValueItem("Set String", vertex, literalNode, text -> text));
        return menu;
    }

    private MenuItem setValueItem(String text, EntityVertex vertex, Node literalNode,
            Function<String, Object> convert) {
        return createMenuItem(text, KometIcon.IconValue.PENCIL, e -> {
            Object current = pendingLiteral(vertex, literalNode);
            Object converted = convert.apply(String.valueOf(current));
            if (!converted.equals(current)) {
                transform(builder -> builder.updateFeatureLiteralValue(
                        (LogicalAxiom.Atom.TypedAtom.Feature) builder.get(vertex.vertexIndex()), converted));
            }
        });
    }

    /**
     * Mounts the leaf affordances on an is-a or role row: a hover-revealed + button and a
     * right-click menu with the classic axiom control's leaf actions (choose replacement /
     * role type / role restriction, remove axiom).
     */
    private void decorateLeafRow(HBox row, EntityVertex rowVertex) {
        if (!isEditable()) {
            return;
        }
        row.getChildren().add(0, createMoveHandle(() -> row, rowVertex));
        StackPane addButton = createAddButton();
        row.getChildren().add(addButton);

        addButton.setOnMouseClicked(e -> {
            buildLeafMenu(row, rowVertex).show(addButton, Side.BOTTOM, 0, 2);
            e.consume();
        });
        row.setOnContextMenuRequested(e -> {
            if (e.getTarget() instanceof Node target && isInsideChip(target, row)) {
                return;
            }
            buildLeafMenu(row, rowVertex).show(row, e.getScreenX(), e.getScreenY());
            e.consume();
        });
    }

    /**
     * Builds the leaf row menu from the row's chips: one choose action per chip (replacement
     * is-a, role type, role restriction) plus removal of the row's axiom. The catalog comes from
     * the rules engine when the provider is wired — its choose-concept submenus map to the inline
     * chip editing; the built-in catalog below is the fallback.
     */
    private ContextMenu buildLeafMenu(HBox row, EntityVertex rowVertex) {
        List<AxiomRuleAction> ruleActions = getRuleActions(rowVertex);
        if (ruleActions != null) {
            ContextMenu ruleMenu = newMenu();
            for (AxiomRuleAction ruleAction : ruleActions) {
                ruleMenu.getItems().add(leafMenuItem(ruleAction, row, rowVertex));
            }
            return ruleMenu;
        }
        ContextMenu menu = newMenu();
        for (Node child : row.getChildren()) {
            if (child instanceof ComponentItemNode chip
                    && chip.getProperties().get(CHIP_VERTEX) instanceof EntityVertex chipVertex
                    && chip.getProperties().get(CHIP_KIND) instanceof ChipKind kind) {
                String label = switch (kind) {
                    case CONCEPT_REFERENCE -> "Choose replacement is-a";
                    case ROLE_TYPE -> "Choose role type";
                    case ROLE_RESTRICTION -> "Choose role restriction";
                    case INTERVAL_ROLE_TYPE -> "Choose interval role type";
                    case INTERVAL_UNIT -> "Choose unit of measure";
                    case FEATURE_TYPE -> "Choose concrete role type";
                };
                menu.getItems().add(createMenuItem(label, KometIcon.IconValue.PENCIL,
                        e -> startChipEdit(chip, chipVertex, kind)));
            }
        }
        if (rowVertex.getMeaningNid() == KernelConcept.INTERVAL_ROLE.nid()) {
            // Mirrors the classic axiom control's interval menu (ChangeIntervalValuesMenu):
            // toggle each bound open/closed, set each bound value.
            boolean lowerOpen = rowVertex.propertyFast(KernelConcept.LOWER_BOUND_OPEN);
            boolean upperOpen = rowVertex.propertyFast(KernelConcept.UPPER_BOUND_OPEN);
            menu.getItems().add(createMenuItem("Set Lower Bound " + (lowerOpen ? "Closed" : "Open"),
                    KometIcon.IconValue.PENCIL, e -> toggleIntervalBoundOpen(row, rowVertex, true)));
            menu.getItems().add(createMenuItem("Set Lower Bound", KometIcon.IconValue.PENCIL,
                    e -> focusBoundField(row, true)));
            menu.getItems().add(createMenuItem("Set Upper Bound", KometIcon.IconValue.PENCIL,
                    e -> focusBoundField(row, false)));
            menu.getItems().add(createMenuItem("Set Upper Bound " + (upperOpen ? "Closed" : "Open"),
                    KometIcon.IconValue.PENCIL, e -> toggleIntervalBoundOpen(row, rowVertex, false)));
        }
        if (rowVertex.getMeaningNid() == KernelConcept.FEATURE.nid()) {
            // Mirrors the classic axiom control's feature menu: choose the comparison operator,
            // set the literal value's type (the value itself is edited inline in the row).
            Menu comparison = new Menu("Choose comparison");
            comparison.getItems().addAll(comparisonItems(rowVertex, row.lookup(".ditree-literal-field")));
            menu.getItems().add(comparison);
            menu.getItems().add(setValueMenu(rowVertex, row.lookup(".ditree-literal-field")));
        }
        menu.getItems().add(new SeparatorMenuItem());
        menu.getItems().add(createMenuItem("Remove axiom", KometIcon.IconValue.TRASH,
                e -> removeVertex(rowVertex)));
        return menu;
    }

    /**
     * Maps one engine-generated leaf action to its menu item: the choose-concept submenus become
     * inline chip edits on the row's matching chip, the interval bound actions become the inline
     * bound editors and value-flow toggles, removal becomes the value-flow transform, anything
     * else runs as the engine generated it.
     */
    private MenuItem leafMenuItem(AxiomRuleAction ruleAction, HBox row, EntityVertex rowVertex) {
        if (ruleAction instanceof AxiomRuleAction.Submenu submenu) {
            ChipKind kind = switch (submenu.text()) {
                case "Choose replacement is-a" -> ChipKind.CONCEPT_REFERENCE;
                case "Choose role type" -> ChipKind.ROLE_TYPE;
                case "Choose role restriction" -> ChipKind.ROLE_RESTRICTION;
                case "Choose interval role type" -> ChipKind.INTERVAL_ROLE_TYPE;
                case "Choose unit of measure" -> ChipKind.INTERVAL_UNIT;
                case "Choose concrete role type" -> ChipKind.FEATURE_TYPE;
                default -> null;
            };
            if (kind != null) {
                Node chip = findChip(row, kind);
                if (chip != null && chip.getProperties().get(CHIP_VERTEX) instanceof EntityVertex chipVertex) {
                    ChipKind chipKind = kind;
                    return createMenuItem(submenu.text(), KometIcon.IconValue.PENCIL,
                            e -> startChipEdit(chip, chipVertex, chipKind));
                }
            }
            // The feature value submenus get inline substitutes: the engine's versions go
            // through modal dialogs (SetValueMenu) or persist without the literal editor's
            // pending value (ChooseConcreteOperatorMenu).
            return switch (submenu.text()) {
                case "Choose comparison" -> {
                    Menu comparison = new Menu(submenu.text());
                    comparison.getItems().addAll(
                            comparisonItems(rowVertex, row.lookup(".ditree-literal-field")));
                    yield comparison;
                }
                case "Set value" -> setValueMenu(rowVertex, row.lookup(".ditree-literal-field"));
                default -> submenu.menu();
            };
        }
        AxiomRuleAction.Command command = (AxiomRuleAction.Command) ruleAction;
        // The engine emits each interval bound action twice — once per bound — distinguished only
        // by its text (same precedent as the ChangeSetType mapping).
        boolean lower = command.text().contains("Lower");
        return switch (command.id()) {
            case "ChangeIntervalBound" -> createMenuItem(command.text(), KometIcon.IconValue.PENCIL,
                    e -> focusBoundField(row, lower));
            case "ChangeIntervalBoundOpen" -> createMenuItem(command.text(), KometIcon.IconValue.PENCIL,
                    e -> toggleIntervalBoundOpen(row, rowVertex, lower));
            default -> defaultMenuItem(ruleAction, rowVertex);
        };
    }

    private Node findChip(HBox row, ChipKind kind) {
        for (Node child : row.getChildren()) {
            if (child instanceof ComponentItemNode && child.getProperties().get(CHIP_KIND) == kind) {
                return child;
            }
        }
        return null;
    }

    /*=========================================================================*
     *                                                                         *
     * Inline concept edit                                                     *
     *                                                                         *
     *=========================================================================*/

    /**
     * A chip's search, open in place of the chip.
     *
     * @param chip   the chip, out of the tree while its search is open
     * @param search what stands in its place: the search and the ✕ that closes it
     */
    private record ChipSearch(Node chip, HBox search) {
    }

    /** The one search open in place of a chip, or null. */
    private ChipSearch chipSearch;
    private final ReadOnlyBooleanWrapper chipSearchOpen = new ReadOnlyBooleanWrapper(this, "chipSearchOpen");
    /** True while a press of a key or of the mouse that began with a search open is still down. */
    private boolean pressOverOpenSearch;
    /**
     * True when the press still down closed the search by taking the cursor out of it. An Undo that
     * press is on (a host's Undo button takes the cursor as it is pressed) has had its effect: the
     * person pressed it to get the chip back, and it must not take back an applied edit as well.
     */
    private boolean searchClosedByThisPress;
    private final EventHandler<InputEvent> pressBegins = e -> {
        searchClosedByThisPress = false;
        pressOverOpenSearch = chipSearch != null;
    };
    private final EventHandler<InputEvent> pressEnds = e -> {
        if (pressOverOpenSearch || searchClosedByThisPress) {
            // After the release has been handled: a button acts on the release.
            Platform.runLater(() -> {
                pressOverOpenSearch = false;
                searchClosedByThisPress = false;
            });
        }
    };
    private Subscription sceneOfPresses;

    /** @return true while a chip's search is open in place of the chip */
    public final ReadOnlyBooleanProperty chipSearchOpenProperty() {
        return chipSearchOpen.getReadOnlyProperty();
    }

    private void installChipSearch(KLDiTreeControl control) {
        // Escape closes the open search, and so does Undo's key when nothing typed is left to take
        // back: the search's text field keeps that key for its own text until then.
        control.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (chipSearch == null) {
                return;
            }
            boolean undoOfTheSearch = UNDO.match(e)
                    && !(e.getTarget() instanceof TextInputControl typed && typed.isUndoable());
            if (e.getCode() == KeyCode.ESCAPE || undoOfTheSearch) {
                closeChipSearch();
                e.consume();
            }
        });
        // A press elsewhere in the tree leaves the search, whether or not it moves the cursor.
        control.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (chipSearch != null && !(e.getTarget() instanceof Node target && isInside(target, chipSearch.search()))) {
                closeChipSearch();
            }
        });
        watchPresses(null, control.getScene());
        sceneOfPresses = control.sceneProperty().subscribe(this::watchPresses);
    }

    private void watchPresses(Scene old, Scene now) {
        if (old != null) {
            old.removeEventFilter(MouseEvent.MOUSE_PRESSED, pressBegins);
            old.removeEventFilter(KeyEvent.KEY_PRESSED, pressBegins);
            old.removeEventFilter(MouseEvent.MOUSE_RELEASED, pressEnds);
            old.removeEventFilter(KeyEvent.KEY_RELEASED, pressEnds);
        }
        if (now != null) {
            now.addEventFilter(MouseEvent.MOUSE_PRESSED, pressBegins);
            now.addEventFilter(KeyEvent.KEY_PRESSED, pressBegins);
            now.addEventFilter(MouseEvent.MOUSE_RELEASED, pressEnds);
            now.addEventFilter(KeyEvent.KEY_RELEASED, pressEnds);
        }
    }

    private static boolean isInside(Node node, Node ancestor) {
        for (Node up = node; up != null; up = up.getParent()) {
            if (up == ancestor) {
                return true;
            }
        }
        return false;
    }

    protected void startChipEdit(Node chip, EntityVertex vertex, ChipKind kind) {
        // One search at a time. The one open may stand in place of this very chip (a menu built
        // before it opened asks again): closing it first puts the chip back where it is looked for.
        closeChipSearch();
        if (!(chip.getParent() instanceof Pane parent)) {
            return;
        }
        int index = parent.getChildren().indexOf(chip);
        String name = chip instanceof ComponentItemNode item && item.getComponentItem() != null
                ? item.getComponentItem().getText() : null;
        boolean named = name != null && !name.isBlank();

        KLComponentControl slot = newSlot();
        slot.setPromptText(named ? "Search for a concept to replace " + name : "Search for a concept");
        slot.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(slot, Priority.ALWAYS);
        HBox search = new HBox(slot, keepButton(named ? "Keep " + name : "Close the search"));
        search.getStyleClass().add("ditree-chip-search");
        search.setAlignment(Pos.CENTER_LEFT);
        if (kind == ChipKind.CONCEPT_REFERENCE) {
            search.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(search, Priority.ALWAYS);
        }
        parent.getChildren().set(index, search);
        chipSearch = new ChipSearch(chip, search);
        chipSearchOpen.set(true);

        slot.entityProperty().subscribe((oldEntity, newEntity) -> {
            if (!KLComponentControl.isEmpty(newEntity)) {
                applyChipEdit(vertex, kind, newEntity.nid());
                // An edit that leaves the tree as it was (the same concept again, or one the editor
                // refuses) draws nothing anew, and the chip comes back.
                if (chipSearch != null && chipSearch.search() == search) {
                    closeChipSearch();
                }
            }
        });
        search.focusWithinProperty().subscribe((was, within) -> {
            if (!within) {
                chipSearchLostCursor(search);
            }
        });
        focusSlot(slot);
    }

    /**
     * The ✕ of a chip's search. It is drawn for as long as the search is open, not only under the
     * pointer: it is how a person who opened the search without meaning to finds the way back.
     */
    private Button keepButton(String says) {
        Region icon = new Region();
        icon.getStyleClass().add("ditree-chip-search-keep-icon");
        Button keep = new Button(null, icon);
        keep.getStyleClass().add("ditree-chip-search-keep");
        // The cursor stays in the search while the button is pressed: the button closes the search.
        keep.setFocusTraversable(false);
        keep.setTooltip(new Tooltip(says));
        keep.setAccessibleText(says);
        keep.setOnAction(e -> closeChipSearch());
        return keep;
    }

    /** The cursor left the search: for another place in the window, or because the window went behind another. */
    private void chipSearchLostCursor(HBox search) {
        if (chipSearch == null || chipSearch.search() != search) {
            return;
        }
        Scene scene = search.getScene();
        // The window went behind another one: the cursor is still in the search, which waits.
        if (scene == null || isInside(scene.getFocusOwner(), search)) {
            return;
        }
        searchClosedByThisPress = pressOverOpenSearch;
        closeChipSearch();
    }

    /**
     * Closes the search open in place of a chip and puts the chip back. Nothing of the value changes:
     * the search was a replacement begun and not made.
     *
     * @return true when a search was open
     */
    public boolean closeChipSearch() {
        ChipSearch open = chipSearch;
        if (open == null) {
            return false;
        }
        chipSearch = null;
        HBox search = open.search();
        Scene scene = search.getScene();
        if (scene != null && isInside(scene.getFocusOwner(), search)) {
            // The cursor goes to the tree before the search leaves it, so Undo's keys reach the
            // control, and the window does not hand the cursor to whatever comes next in it.
            getSkinnable().requestFocus();
        }
        if (search.getParent() instanceof Pane parent) {
            parent.getChildren().set(parent.getChildren().indexOf(search), open.chip());
        }
        chipSearchOpen.set(false);
        return true;
    }

    protected void applyChipEdit(EntityVertex vertex, ChipKind kind, long newConceptNid) {
        transform(builder -> {
            LogicalAxiom axiom = builder.get(vertex.vertexIndex());
            switch (kind) {
                case CONCEPT_REFERENCE, ROLE_RESTRICTION ->
                        builder.updateConceptReference((LogicalAxiom.Atom.ConceptAxiom) axiom, newConceptNid);
                case ROLE_TYPE ->
                        builder.updateRoleType((LogicalAxiom.Atom.TypedAtom.Role) axiom, ConceptFacade.make(newConceptNid));
                case INTERVAL_ROLE_TYPE ->
                        builder.updateIntervalRoleType((LogicalAxiom.Atom.TypedAtom.IntervalRole) axiom,
                                ConceptFacade.make(newConceptNid));
                case INTERVAL_UNIT ->
                        builder.updateIntervalRoleUnitOfMeasure((LogicalAxiom.Atom.TypedAtom.IntervalRole) axiom,
                                ConceptFacade.make(newConceptNid));
                case FEATURE_TYPE ->
                        builder.updateFeatureType((LogicalAxiom.Atom.TypedAtom.Feature) axiom,
                                ConceptFacade.make(newConceptNid));
            }
        });
    }

    /*=========================================================================*
     *                                                                         *
     * Structure menus                                                         *
     *                                                                         *
     *=========================================================================*/

    /**
     * Builds the structure menu of a clause: the same actions the classic axiom control offers for
     * the node type through {@code AxiomFocusedRules} — the legal add items, set-type change, and
     * removal. The catalog comes from the rules engine when the provider is wired; the built-in
     * catalog below is the fallback.
     */
    private ContextMenu buildClauseMenu(EntityVertex vertex, VBox childrenBox) {
        List<AxiomRuleAction> ruleActions = getRuleActions(vertex);
        if (ruleActions != null) {
            ContextMenu ruleMenu = newMenu();
            for (AxiomRuleAction ruleAction : ruleActions) {
                ruleMenu.getItems().add(clauseMenuItem(ruleAction, vertex, childrenBox));
            }
            return ruleMenu;
        }
        ContextMenu menu = newMenu();
        long meaning = vertex.getMeaningNid();
        if (meaning == KernelConcept.ROLE.nid()) {
            // role group: mirrors AxiomFocusedRules.axiomIsRoleGroup
            menu.getItems().add(createMenuItem("Add role", KometIcon.IconValue.PLUS,
                    e -> addRoleTemplate(childrenBox, vertex)));
            menu.getItems().add(createMenuItem("Add interval role", KometIcon.IconValue.PLUS,
                    e -> addIntervalRole(vertex)));
            menu.getItems().add(createMenuItem("Add concrete role", KometIcon.IconValue.PLUS,
                    e -> addConcreteRole(vertex)));
        } else {
            // set: mirrors AxiomFocusedRules.axiomIsSet
            menu.getItems().add(createMenuItem("Add is-a", KometIcon.IconValue.PLUS,
                    e -> addIsATemplate(childrenBox, vertex)));
            menu.getItems().add(createMenuItem("Add role", KometIcon.IconValue.PLUS,
                    e -> addRoleTemplate(childrenBox, vertex)));
            menu.getItems().add(createMenuItem("Add interval role", KometIcon.IconValue.PLUS,
                    e -> addIntervalRole(vertex)));
            menu.getItems().add(createMenuItem("Add role group", KometIcon.IconValue.PLUS,
                    e -> addRoleGroupTemplate(childrenBox, vertex)));
            menu.getItems().add(createMenuItem("Add concrete role", KometIcon.IconValue.PLUS,
                    e -> addConcreteRole(vertex)));
        }
        if (meaning == KernelConcept.SUFFICIENT_SET.nid()) {
            menu.getItems().add(new SeparatorMenuItem());
            MenuItem toNecessary = createMenuItem("Change to necessary set", KometIcon.IconValue.PENCIL,
                    e -> changeSetType(vertex, KernelConcept.NECESSARY_SET));
            // Mirrors AxiomFocusedRules: only one necessary set is allowed per definition.
            toNecessary.setDisable(getSkinnable().getValue().containsVertexWithMeaning(KernelConcept.NECESSARY_SET));
            menu.getItems().add(toNecessary);
        } else if (meaning == KernelConcept.NECESSARY_SET.nid()) {
            menu.getItems().add(new SeparatorMenuItem());
            menu.getItems().add(createMenuItem("Change to sufficient set", KometIcon.IconValue.PENCIL,
                    e -> changeSetType(vertex, KernelConcept.SUFFICIENT_SET)));
        }
        menu.getItems().add(new SeparatorMenuItem());
        menu.getItems().add(createMenuItem("Remove axiom", KometIcon.IconValue.TRASH,
                e -> removeVertex(vertex)));
        return menu;
    }

    protected ContextMenu newMenu() {
        ContextMenu menu = new ContextMenu();
        menu.getStyleClass().add("klcontext-menu");
        return menu;
    }

    private boolean isInsideChip(Node target, Node stop) {
        Node node = target;
        while (node != null && node != stop) {
            if (node instanceof ComponentItemNode) {
                return true;
            }
            node = node.getParent();
        }
        return false;
    }

    /*=========================================================================*
     *                                                                         *
     * Templates for new content                                               *
     *                                                                         *
     *=========================================================================*/

    private void addIsATemplate(VBox childrenBox, EntityVertex setVertex) {
        KLComponentControl slot = newSlot();
        slot.setMaxWidth(Double.MAX_VALUE);
        HBox row = new HBox(slot);
        row.getStyleClass().add("ditree-concept-row");
        HBox.setHgrow(slot, Priority.ALWAYS);
        slot.entityProperty().subscribe((oldEntity, newEntity) -> {
            if (!KLComponentControl.isEmpty(newEntity)) {
                transform(builder -> builder.addToFirstAnd(setVertex.vertexIndex(),
                        builder.ConceptAxiom(newEntity.nid())));
            }
        });
        onEscape(row, () -> childrenBox.getChildren().remove(row));
        focusSlot(slot);
        childrenBox.getChildren().add(row);
        NodeUtils.setShowing(childrenBox, true);
    }

    /**
     * Adds an interval role with the classic axiom control's initial values
     * ({@code AddIntervalRole}: unmodeled role type and unit, interval (0..10)); the user then
     * refines it. Applies immediately — there is no dedicated template row for intervals yet.
     */
    private void addIntervalRole(EntityVertex parentVertex) {
        transform(builder -> {
            LogicalAxiom.Atom.TypedAtom.IntervalRole role = builder.IntervalRole(
                    KometConcept.UNMODELED_ROLE_CONCEPT,
                    BigDecimal.valueOf(0), true, BigDecimal.valueOf(10), true,
                    KometConcept.UNMODELED_ROLE_CONCEPT);
            builder.addToFirstAnd(parentVertex.vertexIndex(), role);
        });
    }

    /**
     * Adds a concrete role (feature) with the classic axiom control's initial values
     * ({@code AddFeature}: anonymous feature type, {@code = 1}); the user then refines it.
     * Applies immediately — there is no dedicated template row for features yet.
     */
    private void addConcreteRole(EntityVertex parentVertex) {
        transform(builder -> builder.addToFirstAnd(parentVertex.vertexIndex(),
                builder.FeatureAxiom(KernelConcept.ANONYMOUS_CONCEPT, KernelConcept.EQUAL_TO, Integer.valueOf(1))));
    }

    private void addRoleTemplate(VBox childrenBox, EntityVertex parentVertex) {
        HBox row = roleTemplateRow((type, restriction) ->
                transform(builder -> builder.addToFirstAnd(parentVertex.vertexIndex(),
                        builder.SomeRole(ConceptFacade.make(type.nid()),
                                builder.ConceptAxiom(restriction.nid())))));
        onEscape(row, () -> childrenBox.getChildren().remove(row));
        childrenBox.getChildren().add(row);
        NodeUtils.setShowing(childrenBox, true);
    }

    private void addRoleGroupTemplate(VBox childrenBox, EntityVertex setVertex) {
        VBox groupChildren = new VBox();
        groupChildren.getStyleClass().add("ditree-children");
        HBox header = new HBox();
        header.getStyleClass().add("ditree-clause-header");
        header.setAlignment(Pos.CENTER_LEFT);
        header.getChildren().addAll(clauseBar("role-group"), clauseLabel("Role group"));
        VBox groupNode = new VBox(header, groupChildren);
        groupNode.getStyleClass().add("ditree-node");

        HBox roleRow = roleTemplateRow((type, restriction) ->
                transform(builder -> builder.addToFirstAnd(setVertex.vertexIndex(),
                        builder.SomeRole(KernelConcept.ROLE_GROUP, builder.And(
                                builder.SomeRole(ConceptFacade.make(type.nid()),
                                        builder.ConceptAxiom(restriction.nid())))))));
        groupChildren.getChildren().add(roleRow);
        onEscape(groupNode, () -> childrenBox.getChildren().remove(groupNode));
        childrenBox.getChildren().add(groupNode);
        NodeUtils.setShowing(childrenBox, true);
    }

    private void addSetTemplate(VBox rootChildrenBox, boolean necessary) {
        VBox setChildren = new VBox();
        setChildren.getStyleClass().add("ditree-children");
        HBox header = new HBox();
        header.getStyleClass().add("ditree-clause-header");
        header.setAlignment(Pos.CENTER_LEFT);
        header.getChildren().addAll(clauseBar(necessary ? "necessary-set" : "sufficient-set"),
                clauseLabel(necessary ? "Necessary set" : "Sufficient set"));
        VBox setNode = new VBox(header, setChildren);
        setNode.getStyleClass().add("ditree-node");

        KLComponentControl slot = newSlot();
        slot.setMaxWidth(Double.MAX_VALUE);
        HBox isARow = new HBox(slot);
        isARow.getStyleClass().add("ditree-concept-row");
        HBox.setHgrow(slot, Priority.ALWAYS);
        slot.entityProperty().subscribe((oldEntity, newEntity) -> {
            if (!KLComponentControl.isEmpty(newEntity)) {
                transform(builder -> {
                    LogicalAxiom.Atom.ConceptAxiom isA = builder.ConceptAxiom(newEntity.nid());
                    if (necessary) {
                        builder.NecessarySet(builder.And(isA));
                    } else {
                        builder.SufficientSet(builder.And(isA));
                    }
                });
            }
        });
        setChildren.getChildren().add(isARow);
        onEscape(setNode, () -> rootChildrenBox.getChildren().remove(setNode));
        focusSlot(slot);
        rootChildrenBox.getChildren().add(setNode);
        NodeUtils.setShowing(rootChildrenBox, true);
    }

    /**
     * Builds a {@code ∃ ( [type slot] ) → [ [restriction slot] ]} template row. The completion
     * action runs once both concepts are picked.
     */
    private HBox roleTemplateRow(BiConsumer<EntityFacade, EntityFacade> onComplete) {
        KLComponentControl typeSlot = newSlot();
        KLComponentControl restrictionSlot = newSlot();

        HBox row = new HBox(clauseBar("role"), operator("∃ ("), typeSlot,
                operator(") → ["), restrictionSlot, operator("]"));
        row.getStyleClass().add("ditree-role-row");
        row.setAlignment(Pos.CENTER_LEFT);

        Runnable maybeComplete = () -> {
            if (!KLComponentControl.isEmpty(typeSlot.getEntity())
                    && !KLComponentControl.isEmpty(restrictionSlot.getEntity())) {
                onComplete.accept(typeSlot.getEntity(), restrictionSlot.getEntity());
            }
        };
        showPendingChipWhenPicked(row, typeSlot, maybeComplete);
        showPendingChipWhenPicked(row, restrictionSlot, maybeComplete);
        focusSlot(typeSlot);
        return row;
    }

    /**
     * While a template waits for its other concept, a picked slot renders as a regular chip —
     * clicking it or its ✕ reopens the slot to change the pick. The slot keeps the picked entity
     * (the template commits from it); the chip is purely presentation.
     */
    private void showPendingChipWhenPicked(HBox row, KLComponentControl slot, Runnable maybeComplete) {
        slot.entityProperty().subscribe((oldEntity, newEntity) -> {
            if (KLComponentControl.isEmpty(newEntity)) {
                return;
            }
            ComponentItemNode chip = ComponentItemNodeFactory.create(
                    getSkinnable().getComponentItemResolver().apply(newEntity.nid()));
            chip.setShowDragHandleOnHover(true);
            chip.setShowDiscardButtonOnHover(true);
            Runnable reopenSlot = () -> {
                slot.setEntity(BLANK_CONCEPT.toProxy());
                row.getChildren().set(row.getChildren().indexOf(chip), slot);
                focusSlot(slot);
            };
            chip.setOnDiscardAction(reopenSlot);
            chip.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 1 && e.isStillSincePress()) {
                    reopenSlot.run();
                    e.consume();
                }
            });
            row.getChildren().set(row.getChildren().indexOf(slot), chip);
            maybeComplete.run();
        });
    }

    /*=========================================================================*
     *                                                                         *
     * Structural move                                                         *
     *                                                                         *
     *=========================================================================*/

    /** The drag payload of a structural move: the index of the vertex moving within this tree. */
    private static final DataFormat DITREE_VERTEX_FORMAT = dataFormat("application/x-komet-ditree-vertex");
    private static final PseudoClass MOVE_TARGET_PSEUDO_CLASS = PseudoClass.getPseudoClass("move-target");
    /** Node property keys marking a clause's header and children box as one move target. */
    private static final String CLAUSE_VERTEX = "ditree-clause-vertex";
    private static final String CLAUSE_HEADER = "ditree-clause-header";

    /** The vertex this skin is dragging, or null while no structural move is in progress. */
    private EntityVertex movingVertex;
    private Node highlightedMoveTarget;

    private static DataFormat dataFormat(String mimeType) {
        DataFormat existing = DataFormat.lookupMimeType(mimeType);
        return existing != null ? existing : new DataFormat(mimeType);
    }

    /**
     * Marks a clause as a structural move target: its header and its children box both resolve
     * to the clause's vertex, so a drop anywhere inside the clause lands in it.
     *
     * @param header      the clause's header row, which shows the target highlight
     * @param childrenBox the clause's children
     * @param clause      the clause vertex
     */
    protected void markMoveTarget(HBox header, VBox childrenBox, EntityVertex clause) {
        for (Node node : List.of(header, childrenBox)) {
            node.getProperties().put(CLAUSE_VERTEX, clause);
            node.getProperties().put(CLAUSE_HEADER, header);
        }
    }

    /**
     * Builds the move handle of a row: dragging it starts a structural move of the vertex, with a
     * snapshot of the row (or of the whole clause, for a role group) as the drag image.
     *
     * @param dragViewSource the node pictured while dragging
     * @param vertex         the vertex the handle moves
     * @return the handle, to place first in the row
     */
    protected Node createMoveHandle(Supplier<Node> dragViewSource, EntityVertex vertex) {
        Label handle = new Label("⠿");
        handle.getStyleClass().add("ditree-move-handle");
        handle.setOnDragDetected(e -> {
            if (!isEditable()) {
                return;
            }
            movingVertex = vertex;
            Dragboard dragboard = handle.startDragAndDrop(TransferMode.MOVE);
            ClipboardContent content = new ClipboardContent();
            content.put(DITREE_VERTEX_FORMAT, Integer.toString(vertex.vertexIndex()));
            dragboard.setContent(content);
            Node viewSource = dragViewSource.get();
            if (viewSource != null) {
                SnapshotParameters parameters = new SnapshotParameters();
                parameters.setFill(Color.TRANSPARENT);
                dragboard.setDragView(viewSource.snapshot(parameters, null));
            }
            e.consume();
        });
        handle.setOnDragDone(e -> {
            movingVertex = null;
            setMoveTarget(null);
            e.consume();
        });
        return handle;
    }

    /**
     * Routes structural move gestures through one filter on the tree container, ahead of the
     * chips' own drop handling (which takes component drags only): the innermost clause under the
     * pointer that takes the moving vertex is the target, the gesture's own clause stops the
     * search, and every other drag passes through untouched.
     */
    private void installStructuralMove() {
        treeContainer.addEventFilter(DragEvent.DRAG_OVER, e -> {
            if (!isMoveGesture(e)) {
                return;
            }
            Node target = moveTargetAt(e);
            if (target != null) {
                e.acceptTransferModes(TransferMode.MOVE);
            }
            setMoveTarget(target);
            e.consume();
        });
        treeContainer.addEventFilter(DragEvent.DRAG_DROPPED, e -> {
            if (!isMoveGesture(e)) {
                return;
            }
            Node target = moveTargetAt(e);
            EntityVertex moving = movingVertex;
            setMoveTarget(null);
            boolean moved = false;
            if (target != null && target.getProperties().get(CLAUSE_VERTEX) instanceof EntityVertex clause) {
                moveVertex(moving, clause);
                moved = true;
            }
            e.setDropCompleted(moved);
            e.consume();
        });
        treeContainer.addEventHandler(DragEvent.DRAG_EXITED, e -> setMoveTarget(null));
    }

    private boolean isMoveGesture(DragEvent event) {
        return movingVertex != null && isEditable() && event.getDragboard().hasContent(DITREE_VERTEX_FORMAT);
    }

    /** The header of the clause a drop at the event's position would land in, or null. */
    private Node moveTargetAt(DragEvent event) {
        DiTreeEntity tree = getSkinnable().getValue();
        if (tree == null) {
            return null;
        }
        Optional<EntityVertex> currentContainer = tree.predecessor(movingVertex);
        for (Node node = event.getTarget() instanceof Node picked ? picked : null;
             node != null && node != treeContainer; node = node.getParent()) {
            if (node.getProperties().get(CLAUSE_VERTEX) instanceof EntityVertex clause) {
                boolean ownClause = currentContainer.isPresent() && containerOf(clause, tree)
                        .map(container -> container.vertexIndex() == currentContainer.get().vertexIndex())
                        .orElse(false);
                if (ownClause) {
                    return null;
                }
                if (canMove(movingVertex, clause, tree)) {
                    return (Node) node.getProperties().get(CLAUSE_HEADER);
                }
            }
        }
        return null;
    }

    private void setMoveTarget(Node target) {
        if (highlightedMoveTarget == target) {
            return;
        }
        if (highlightedMoveTarget != null) {
            highlightedMoveTarget.pseudoClassStateChanged(MOVE_TARGET_PSEUDO_CLASS, false);
        }
        highlightedMoveTarget = target;
        if (target != null) {
            target.pseudoClassStateChanged(MOVE_TARGET_PSEUDO_CLASS, true);
        }
    }

    /**
     * Whether a vertex can move into a clause: never into itself or its own subtree, only into a
     * clause with a container to hold it, never where it already is, and only where admission
     * allows it ({@link #admitsChild(EntityVertex, EntityVertex, DiTreeEntity)}).
     *
     * @param child  the moving vertex
     * @param clause the candidate clause
     * @param tree   the current tree
     * @return true when a drop of the child on the clause is a legal move
     */
    public final boolean canMove(EntityVertex child, EntityVertex clause, DiTreeEntity tree) {
        if (tree == null || child == null || clause.vertexIndex() == child.vertexIndex()) {
            return false;
        }
        for (Optional<EntityVertex> up = tree.predecessor(clause); up.isPresent(); up = tree.predecessor(up.get())) {
            if (up.get().vertexIndex() == child.vertexIndex()) {
                return false;
            }
        }
        Optional<EntityVertex> container = containerOf(clause, tree);
        Optional<EntityVertex> current = tree.predecessor(child);
        if (container.isEmpty() || current.isEmpty()
                || container.get().vertexIndex() == current.get().vertexIndex()) {
            return false;
        }
        return admitsChild(clause, child, tree);
    }

    /**
     * The admission answer to a structural move: whether this clause takes this vertex. For
     * EL++, a logical set takes is-a references, roles, role groups, interval roles and
     * features; a role group takes roles, interval roles and features — never an is-a and never
     * another role group. A skin for another adaptor layer overrides this for its own clauses and
     * defers to it for the EL++ ones.
     *
     * @param clause the clause the vertex would move into
     * @param child  the moving vertex
     * @param tree   the current tree
     * @return true when the clause admits the vertex
     */
    protected boolean admitsChild(EntityVertex clause, EntityVertex child, DiTreeEntity tree) {
        long childMeaning = child.getMeaningNid();
        boolean typedAtom = (childMeaning == KernelConcept.ROLE.nid() && !isRoleGroup(child))
                || childMeaning == KernelConcept.INTERVAL_ROLE.nid()
                || childMeaning == KernelConcept.FEATURE.nid();
        if (isLogicalSet(clause)) {
            return typedAtom || isRoleGroup(child) || childMeaning == KernelConcept.CONCEPT_REFERENCE.nid();
        }
        if (isRoleGroup(clause)) {
            return typedAtom;
        }
        return false;
    }

    /**
     * The vertex that holds a clause's members: for EL++ sets and role groups, the single
     * {@code AND} beneath the clause. Empty when the clause has none. A skin for another adaptor layer
     * overrides this when its clauses hold their members directly.
     *
     * @param clause the clause vertex
     * @param tree   the current tree
     * @return the container vertex, if the clause has one
     */
    protected Optional<EntityVertex> containerOf(EntityVertex clause, DiTreeEntity tree) {
        var successors = tree.successors(clause);
        if (successors.size() == 1 && successors.getFirst().getMeaningNid() == KernelConcept.AND.nid()) {
            return Optional.of(successors.getFirst());
        }
        return Optional.empty();
    }

    /**
     * Moves a vertex, with its subtree, into a clause, appended after the clause's members. The
     * moved vertices keep their UUIDs, so the move reads as a move to vertex identity, not as a
     * removal and an addition. A role group the move leaves empty is removed with it.
     *
     * @param child        the vertex to move
     * @param targetClause the clause to move it into
     * @return true when the move was legal and applied
     */
    public boolean moveVertex(EntityVertex child, EntityVertex targetClause) {
        if (!canMove(child, targetClause, getSkinnable().getValue())) {
            return false;
        }
        applyTreeEdit(tree -> {
            if (!canMove(child, targetClause, tree)) {
                return tree;
            }
            EntityVertex container = containerOf(targetClause, tree).orElseThrow();
            EntityVertex oldContainer = tree.predecessor(child).orElseThrow();
            DiTreeEntity moved = reparent(tree, child, container);
            if (moved.successors(moved.vertex(oldContainer.vertexIndex())).isEmpty()) {
                Optional<EntityVertex> emptied = moved.predecessor(moved.vertex(oldContainer.vertexIndex()));
                if (emptied.isPresent() && isRoleGroup(emptied.get())) {
                    return moved.removeVertex(emptied.get().vertexIndex()).build();
                }
            }
            return moved;
        });
        return true;
    }

    /**
     * Copies a tree with one vertex (and its subtree) hung under a new parent, appended after the
     * parent's other successors. Every vertex is copied at its own index, so the source tree is
     * left untouched (it may be held for undo) and every vertex keeps its UUID.
     *
     * @param tree      the source tree
     * @param child     the vertex to re-parent
     * @param newParent the vertex to hang it under
     * @return the re-parented tree
     */
    protected static DiTreeEntity reparent(DiTreeEntity tree, EntityVertex child, EntityVertex newParent) {
        EntityVertex[] copies = new EntityVertex[tree.vertexMap().size()];
        DiTreeEntity.Builder builder = DiTreeEntity.builder();
        builder.setRoot(copyOf(tree.root(), copies));
        copyEdges(tree, tree.root(), child.vertexIndex(), newParent.vertexIndex(), copies, builder);
        return builder.build();
    }

    private static void copyEdges(DiTreeEntity tree, EntityVertex parent, int movingIndex, int newParentIndex,
                                  EntityVertex[] copies, DiTreeEntity.Builder builder) {
        for (EntityVertex successor : tree.successors(parent)) {
            if (successor.vertexIndex() == movingIndex) {
                continue;
            }
            builder.addEdge(copyOf(successor, copies), copies[parent.vertexIndex()]);
            copyEdges(tree, successor, movingIndex, newParentIndex, copies, builder);
        }
        if (parent.vertexIndex() == newParentIndex) {
            EntityVertex moving = tree.vertex(movingIndex);
            builder.addEdge(copyOf(moving, copies), copies[parent.vertexIndex()]);
            copyEdges(tree, moving, movingIndex, newParentIndex, copies, builder);
        }
    }

    private static EntityVertex copyOf(EntityVertex vertex, EntityVertex[] copies) {
        if (copies[vertex.vertexIndex()] == null) {
            copies[vertex.vertexIndex()] = vertex.copyWithNewIndex(vertex.vertexIndex());
        }
        return copies[vertex.vertexIndex()];
    }

    private static boolean isLogicalSet(EntityVertex vertex) {
        long meaning = vertex.getMeaningNid();
        return meaning == KernelConcept.NECESSARY_SET.nid()
                || meaning == KernelConcept.SUFFICIENT_SET.nid()
                || meaning == KernelConcept.INCLUSION_SET.nid();
    }

    private static boolean isRoleGroup(EntityVertex vertex) {
        if (vertex.getMeaningNid() != KernelConcept.ROLE.nid()) {
            return false;
        }
        ConceptFacade roleType = vertex.propertyFast(KernelConcept.ROLE_TYPE);
        return roleType != null && PublicId.equals(roleType.publicId(), KernelConcept.ROLE_GROUP.publicId());
    }

    /*=========================================================================*
     *                                                                         *
     * Undo and redo                                                           *
     *                                                                         *
     *=========================================================================*/

    private static final int UNDO_DEPTH = 100;
    private static final KeyCombination UNDO = new KeyCodeCombination(KeyCode.Z, KeyCombination.SHORTCUT_DOWN);
    private static final KeyCombination REDO = new KeyCodeCombination(KeyCode.Z,
            KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination REDO_ALTERNATE = new KeyCodeCombination(KeyCode.Y,
            KeyCombination.SHORTCUT_DOWN);

    /** Trees to return to, most recent first; every one is a tree the control held. */
    private final Deque<DiTreeEntity> undoHistory = new ArrayDeque<>();
    private final Deque<DiTreeEntity> redoHistory = new ArrayDeque<>();
    /** True while this skin sets the value itself, so the change is not read as an outside one. */
    private boolean settingOwnValue;

    private void installUndo(KLDiTreeControl control) {
        control.valueProperty().addListener((observable, oldTree, newTree) -> {
            if (!settingOwnValue) {
                undoHistory.clear();
                redoHistory.clear();
            }
        });
        // Text editors inside the tree (search controls, bounds, literals) consume their own undo
        // keys; only presses they leave reach this handler.
        control.addEventHandler(KeyEvent.KEY_PRESSED, e -> {
            if (!isEditable()) {
                return;
            }
            if (REDO.match(e) || REDO_ALTERNATE.match(e)) {
                if (redo()) {
                    e.consume();
                }
            } else if (UNDO.match(e) && undo()) {
                e.consume();
            }
        });
        // A click in the tree takes focus to the control, so the undo keys reach it.
        control.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (isEditable() && !control.isFocusWithin()
                    && !(e.getTarget() instanceof Node target && isInsideTextInput(target))) {
                control.requestFocus();
            }
        });
    }

    private static boolean isInsideTextInput(Node node) {
        for (Node up = node; up != null; up = up.getParent()) {
            if (up instanceof TextInputControl) {
                return true;
            }
        }
        return false;
    }

    private void setOwnValue(DiTreeEntity tree) {
        settingOwnValue = true;
        try {
            getSkinnable().setValue(tree);
        } finally {
            settingOwnValue = false;
        }
    }

    /**
     * Takes back the last step. A search open in place of a chip is a step begun and not made, and
     * the first to go: it is closed and its chip put back. With none open, the control returns to
     * the tree it had before the last edit.
     *
     * @return true when a search was closed or there was an edit to undo
     */
    public boolean undo() {
        // The second case: the press of this Undo closed the search itself, by taking the cursor.
        if (closeChipSearch() || searchClosedByThisPress) {
            searchClosedByThisPress = false;
            return true;
        }
        if (undoHistory.isEmpty()) {
            return false;
        }
        DiTreeEntity current = getSkinnable().getValue();
        DiTreeEntity previous = undoHistory.pop();
        if (current != null) {
            redoHistory.push(current);
        }
        setOwnValue(previous);
        return true;
    }

    /**
     * Re-applies the edit the last undo took back.
     *
     * @return true when there was an undone edit to redo
     */
    public boolean redo() {
        if (redoHistory.isEmpty()) {
            return false;
        }
        DiTreeEntity current = getSkinnable().getValue();
        DiTreeEntity next = redoHistory.pop();
        if (current != null) {
            undoHistory.push(current);
        }
        setOwnValue(next);
        return true;
    }

    /** @return true when a chip's search is open, or there is an edit to undo */
    public boolean canUndo() {
        return chipSearch != null || !undoHistory.isEmpty();
    }

    /** @return true when there is an undone edit to redo */
    public boolean canRedo() {
        return !redoHistory.isEmpty();
    }

    /*=========================================================================*
     *                                                                         *
     * Slots and tree transformations                                          *
     *                                                                         *
     *=========================================================================*/

    protected KLComponentControl newSlot() {
        KLComponentControl slot = control().getComponentSlotFactory().get();
        slot.getStyleClass().add("ditree-slot");
        return slot;
    }

    protected void onEscape(Node node, Runnable action) {
        node.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                action.run();
                e.consume();
            }
        });
    }

    protected void focusSlot(KLComponentControl slot) {
        Platform.runLater(() -> {
            // The skin only exists after a CSS pass; force it so the inner search text field is
            // there to receive focus, letting the user type the search right away.
            slot.applyCss();
            Node searchTextField = slot.lookup(".concept-text-field");
            if (searchTextField != null) {
                searchTextField.requestFocus();
            } else {
                slot.requestFocus();
            }
        });
    }

    /**
     * Applies a tree-level edit: the function receives the control's current tree (null when
     * there is no definition yet) and returns the tree to set as the new value, which re-renders
     * and propagates to the bound field. Every edit of this skin goes through here, so a subclass
     * rendering another adaptor layer over the same {@link DiTreeEntity} applies its own builder's
     * edits by the same path, and a nested EL++ edit inside such a tree is an edit of the
     * extracted subtree spliced back by that subclass.
     */
    protected void applyTreeEdit(UnaryOperator<DiTreeEntity> edit) {
        DiTreeEntity before = getSkinnable().getValue();
        DiTreeEntity after = edit.apply(before);
        setOwnValue(after);
        // A first definition has nothing to return to (the field holds no tree to restore), and an
        // edit that leaves the same tree is no step to undo.
        if (before != null && after != null && !Objects.equals(before, after)) {
            undoHistory.push(before);
            while (undoHistory.size() > UNDO_DEPTH) {
                undoHistory.removeLast();
            }
            redoHistory.clear();
        }
    }

    /**
     * Applies an edit to the current definition through a {@link LogicalExpressionBuilder} — the
     * same transformation API the classic axiom rule actions use — and sets the resulting tree as
     * the control's value. A null current value starts a fresh definition (root vertex only).
     */
    private void transform(Consumer<LogicalExpressionBuilder> edit) {
        applyTreeEdit(tree -> {
            LogicalExpressionBuilder builder = tree == null
                    ? new LogicalExpressionBuilder()
                    : new LogicalExpressionBuilder(tree);
            edit.accept(builder);
            return toTree(builder.build());
        });
    }

    private void changeSetType(EntityVertex setVertex, ConceptFacade newSetMeaning) {
        transform(builder -> builder.changeSetType(
                (LogicalAxiom.LogicalSet) builder.get(setVertex.vertexIndex()), newSetMeaning));
    }

    protected void removeVertex(EntityVertex vertex) {
        applyTreeEdit(tree -> tree.removeVertex(vertex.vertexIndex()).build());
    }

    private static DiTreeEntity toTree(LogicalExpression expression) {
        return switch (expression.sourceGraph()) {
            case DiTreeEntity tree -> tree;
            case DiTreeEntity.Builder builder -> builder.build();
            default -> throw new IllegalStateException("Unexpected source graph: " + expression.sourceGraph());
        };
    }
}