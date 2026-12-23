package dev.ikm.komet.kview.controls;

import dev.ikm.komet.framework.Identicon;
import dev.ikm.komet.framework.dnd.KonceptDragGlyph;
import dev.ikm.komet.kview.controls.skin.KLConceptNavigatorTreeViewSkin;
import dev.ikm.komet.layout.controls.IconRegion;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.EntityFacade;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.PauseTransition;
import javafx.animation.RotateTransition;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import javafx.util.Duration;
import javafx.util.Subscription;

import java.text.MessageFormat;
import java.util.ResourceBundle;

/**
 * <p>A ConceptTile is an {@link HBox} container that renders:
 * - A custom disclosure node
 * - The identicon of the concept, muted unless the row is hovered, selected or the control's active component
 * - An indication of defined concept, for a given {@link ConceptNavigatorTreeItem}
 * - The description of a {@link dev.ikm.tinkar.terms.ConceptFacade}, for a given {@link ConceptNavigatorTreeItem}
 * - a selection button
 * - a show lineage button
 * <p>The concept tile is set as the graphic node of a {@link KLConceptNavigatorTreeCell} and when
 * {@link KLConceptNavigatorTreeCell#updateItem(ConceptFacade, boolean)} is called, the {@link #conceptProperty()}
 * gets updated with the @link ConceptNavigatorTreeItem} for such cell, and the tile components get updated
 * accordingly.</p>
 * <p>Different pseudoClasses are applied to visualize additional states like long-hovered or selected state, or drag
 * gestures</p>
 * @see ConceptNavigatorTreeItem#definedProperty()
 * @see ConceptNavigatorTreeItem.STATE
 */
public class ConceptTile extends HBox {

    private static final PseudoClass EXPANDED_PSEUDO_CLASS = PseudoClass.getPseudoClass("expanded");
    private static final PseudoClass LEAF_PSEUDO_CLASS = PseudoClass.getPseudoClass("leaf");
    /** The concept is loading its children, and has been for long enough to say so: a spinner takes the place of the arrow. */
    private static final PseudoClass LOADING_PSEUDO_CLASS = PseudoClass.getPseudoClass("loading");
    /** How long the spinner takes to turn once. */
    private static final Duration SPIN_DURATION = Duration.millis(900);
    static final PseudoClass DEFINED_PSEUDO_CLASS = PseudoClass.getPseudoClass("defined");
    /** A concept a filtered navigator shows only because it leads to a concept that matches the filter. */
    private static final PseudoClass FILTER_CONTEXT_PSEUDO_CLASS = PseudoClass.getPseudoClass("filter-context");
    /** The concept is the control's active component, such as the one in the journal's focused window. */
    private static final PseudoClass ACTIVE_COMPONENT_PSEUDO_CLASS = PseudoClass.getPseudoClass("active-component");
    /** Side of the row's identicon, in pixels. */
    private static final double IDENTICON_SIZE = 16;
    public static final PseudoClass DRAG_SELECTED_PSEUDO_CLASS = PseudoClass.getPseudoClass("drag-selected");

    private final KLConceptNavigatorTreeCell cell;
    private final KLConceptNavigatorControl treeView;
    private KLConceptNavigatorTreeViewSkin treeViewSkin;

    private final IconRegion disclosureIconRegion;
    private final StackPane disclosurePane;
    private final Region spinner = new Region();
    private final RotateTransition spin = new RotateTransition(SPIN_DURATION, spinner);
    private final ImageView identicon = new ImageView();
    private final Label conceptLabel;
    private final StackPane treePane;
    private final ConceptNavigatorTooltip conceptNavigatorTooltip;
    private final ResourceBundle resources = ResourceBundle.getBundle("dev.ikm.komet.kview.controls.concept-navigator");

    private Subscription subscription;
    private PauseTransition hoverTransition;
    /** This tile's concept is the long-hovered one: the trail of its ancestors is drawn. */
    private boolean longHovered;

    /**
     * <p>Creates a {@link ConceptTile} instance.
     * <p>The custom disclosure node replaces the one from the regular treeCell, and takes care of
     * expanding or collapsing the related treeItem.</p>
     * <p>The select pane allows dragging this concept tile to the {@link KLWorkspace}.
     * @param cell the {@link KLConceptNavigatorTreeCell} for which this tile is the graphic node
     * @param treeView the {@link KLConceptNavigatorControl}
     */
    public ConceptTile(KLConceptNavigatorTreeCell cell, KLConceptNavigatorControl treeView) {
        this.cell = cell;
        this.treeView = treeView;
        treeView.skinProperty().subscribe(skin -> this.treeViewSkin = (KLConceptNavigatorTreeViewSkin) skin);

        disclosureIconRegion = new IconRegion();
        spinner.getStyleClass().add("spinner");
        spinner.setVisible(false);
        spin.setByAngle(360);
        spin.setCycleCount(Animation.INDEFINITE);
        spin.setInterpolator(Interpolator.LINEAR);
        // The spinner turns only while it shows on a tile that is in a window.
        sceneProperty().subscribe(this::updateSpin);
        disclosurePane = new StackPane(disclosureIconRegion, spinner);
        disclosurePane.getStyleClass().add("region");
        disclosurePane.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (e.isPrimaryButtonDown() && cell.getTreeItem() != null) {
                cell.getTreeItem().setExpanded(!cell.getTreeItem().isExpanded());
                e.consume();
            }
        });
        IconRegion selectIconRegion = new IconRegion("icon", "select");
        StackPane selectPane = new StackPane(selectIconRegion);
        selectPane.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            getConcept().setHighlighted(false);
            if (e.getButton() == MouseButton.PRIMARY) {
                cell.pseudoClassStateChanged(DRAG_SELECTED_PSEUDO_CLASS, true);
            }
            e.consume();
        });
        selectPane.addEventFilter(MouseEvent.MOUSE_RELEASED, e -> {
            cell.pseudoClassStateChanged(DRAG_SELECTED_PSEUDO_CLASS, false);
            e.consume();
        });
        selectPane.getStyleClass().addAll("region", "select");

        IconRegion treeIconRegion = new IconRegion("icon", "tree");
        treePane = new StackPane(treeIconRegion);
        Tooltip treeTooltip = new Tooltip(resources.getString("alternate.parents")) {

            /**
             * Show tooltip at the right border of the stackPane
             */
            @Override
            protected void show() {
                final Bounds bounds = treePane.localToScreen(treePane.getBoundsInLocal());
                Point2D anchor = new Point2D(bounds.getMaxX() + 2, bounds.getMinY());
                setAnchorX(anchor.getX());
                setAnchorY(anchor.getY());
                super.show();
            }
        };
        Tooltip.install(treePane, treeTooltip);
        // The row has a tooltip too, and of two nested nodes the outer one's tooltip wins: a pointer
        // move over this button stops here, so that the button's own tooltip is the one that shows.
        treePane.addEventHandler(MouseEvent.MOUSE_MOVED, MouseEvent::consume);
        treePane.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                getConcept().setHighlighted(false);
                getConcept().setViewLineage(!getConcept().isViewLineage());
            }
            e.consume();
        });
        treePane.managedProperty().bind(treePane.visibleProperty());
        treePane.getStyleClass().addAll("region", "tree");
        // The marks follow the control's settings for as long as the tile lives — the cell's
        // lifetime, which is the control's own (ikmdev/komet-desktop#153).
        treeView.showDefinitionStatusProperty().subscribe(this::updateDefinedMark);
        treeView.showMultipleParentsProperty().subscribe(this::updateMultiParentMark);

        identicon.setFitWidth(IDENTICON_SIZE);
        identicon.setFitHeight(IDENTICON_SIZE);
        identicon.getStyleClass().add("identicon");
        HBox.setMargin(identicon, new Insets(0, 2, 0, 4));
        // Shown or left out of the row with the control's setting; a tile lives as long as the control.
        identicon.visibleProperty().bind(treeView.showIdenticonsProperty());
        identicon.managedProperty().bind(treeView.showIdenticonsProperty());
        // Full colour only where the user is looking or working: the hovered row, the selected
        // row, and the row of the control's active component.
        cell.hoverProperty().subscribe(this::updateEmphasis);
        cell.selectedProperty().subscribe(this::updateEmphasis);
        treeView.focusInsideProperty().subscribe(this::updateEmphasis);
        treeView.activeComponentProperty().subscribe(this::updateEmphasis);

        Region ellipse = new Region();
        ellipse.getStyleClass().add("ellipse");
        conceptLabel = new Label(null);
        conceptLabel.getStyleClass().add("concept-label");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        getChildren().addAll(disclosurePane, identicon, ellipse, conceptLabel, spacer, selectPane, treePane);
        getStyleClass().add("concept-tile");

        // On the whole row, not only on its text.
        conceptNavigatorTooltip = new ConceptNavigatorTooltip(this, treeView.activationProperty());

        selectPane.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            e.consume();
            if (e.getButton() == MouseButton.PRIMARY) {
                treeViewSkin.setDraggingAllowed(false);
            }
        });
        selectPane.addEventFilter(MouseEvent.MOUSE_RELEASED, e -> treeViewSkin.setDraggingAllowed(true));
        selectPane.addEventFilter(MouseEvent.DRAG_DETECTED, e -> {
            if (e.getButton() == MouseButton.PRIMARY && !cell.isEmpty()) {
                beginConceptDrag();
                cell.pseudoClassStateChanged(DRAG_SELECTED_PSEUDO_CLASS, false);
                treeViewSkin.setDraggingAllowed(true);
            }
            e.consume();
        });
        selectPane.setOnDragDone(e -> treeViewSkin.setDraggingAllowed(true));
        // The whole tile is a drag source, not only the hover select affordance: a pattern row
        // drags from anywhere on the row (its badge is the drag source), and a concept row must
        // feel the same (ikmdev/komet#882). Ordering keeps the existing gestures intact — the
        // skin's tree-level filter consumes a multi-selection drag before this fires, and the
        // select affordance's own filter consumes its gesture — so this handles exactly the plain
        // row press that previously started nothing.
        setOnDragDetected(e -> {
            if (e.getButton() == MouseButton.PRIMARY && !cell.isEmpty()) {
                beginConceptDrag();
                e.consume();
            }
        });
    }

    /**
     * Starts the canonical concept drag from this tile: the navigator's own format plus the
     * standard component proxies (ike-issues#638) on the dragboard, and the generated
     * {@link KonceptDragGlyph} as the drag image — built from the concept's identity rather than a
     * snapshot of this tile, which is a tree row and so could never be the pill
     * (ike-issues#854). Shared by the select affordance and the whole-tile drag source so the two
     * gestures cannot drift apart.
     */
    private void beginConceptDrag() {
        ConceptNavigatorTreeItem treeItem = (ConceptNavigatorTreeItem) cell.getTreeItem();
        ConceptNavigatorUtils.putConceptOnDragboard(startDragAndDrop(TransferMode.COPY_OR_MOVE), treeItem.getValue(),
                treeItem.toString(), treeView.getNavigator().getViewCalculator());
    }

    /**
     * <p>The concept property holds the {@link ConceptNavigatorTreeItem} of a given {@link KLConceptNavigatorTreeCell},
     * for which this tile is the graphic node.
     * <p>When the property gets invalidated, the tile gets cleaned up first, and then, if there is a valid
     * treeItem, its components get properly updated.</p>
     */
    private final ObjectProperty<ConceptNavigatorTreeItem> conceptProperty = new SimpleObjectProperty<>(this, "concept") {
        @Override
        protected void invalidated() {
            if (subscription != null) {
                subscription.unsubscribe();
            }
            endLongHover();
            cell.tagProperty().unbind();
            cell.setTag(ConceptNavigatorTreeItem.TAG.NONE);
            cell.highlightedProperty().unbind();
            cell.setHighlighted(false);
            cell.viewLineageProperty().unbind();
            cell.setViewLineage(false);
            ConceptNavigatorTreeItem treeItem = get();
            updateDefinedMark();
            updateMultiParentMark();
            identicon.setImage(treeItem != null && treeItem.getValue() != null
                    ? Identicon.generateIdenticonImage(treeItem.getValue().publicId()) : null);
            updateEmphasis();
            pseudoClassStateChanged(FILTER_CONTEXT_PSEUDO_CLASS, treeItem != null && treeItem.getValue() != null
                    && treeView.getNavigator() instanceof FilteredNavigator filteredNavigator
                    && !filteredNavigator.isMatch(treeItem.getValue().nid()));
            if (treeItem != null) {
                subscription = treeItem.rechecksProperty().subscribe(() -> showContent(treeItem));
                showContent(treeItem);
                subscription = subscription.and(treeItem.expandedProperty().subscribe(e -> disclosurePane.pseudoClassStateChanged(EXPANDED_PSEUDO_CLASS, e)));
                subscription = subscription.and(treeItem.expandedProperty().subscribe(ConceptTile.this::updateLoading));
                subscription = subscription.and(treeItem.loadingProperty().subscribe(ConceptTile.this::updateLoading));
                subscription = subscription.and(treeItem.loadingChildCountProperty().subscribe(ConceptTile.this::updateLoading));
                subscription = subscription.and(hoverProperty().subscribe(isHover -> {
                    if (isHover) {
                        startLongHover(treeItem);
                    } else {
                        endLongHover();
                    }
                }));

                cell.viewLineageProperty().bind(treeItem.viewLineageProperty());
                cell.tagProperty().bind(treeItem.tagProperty());
                cell.highlightedProperty().bind(treeItem.highlightedProperty());
            } else {
                conceptLabel.setText(null);
            }
            updateLoading();
        }
    };
    public final ObjectProperty<ConceptNavigatorTreeItem> conceptProperty() {
       return conceptProperty;
    }
    public final ConceptNavigatorTreeItem getConcept() {
       return conceptProperty.get();
    }
    public final void setConcept(ConceptNavigatorTreeItem value) {
        conceptProperty.set(value);
    }

    /**
     * While the item loads its children, shows the spinner in place of the arrow, and, if the row is open, gives
     * the cell what to say in a row below this tile: that concepts are coming, with their number once it is known.
     */
    private void updateLoading() {
        ConceptNavigatorTreeItem treeItem = getConcept();
        boolean open = treeItem != null && treeItem.isExpanded();
        boolean loading = treeItem != null && treeItem.isLoading();
        int count = treeItem == null ? 0 : treeItem.getLoadingChildCount();
        disclosurePane.pseudoClassStateChanged(LOADING_PSEUDO_CLASS, loading);
        spinner.setVisible(loading);
        disclosureIconRegion.setVisible(!loading);
        if (loading && open) {
            cell.setLoadingMessage(count > 0 ? MessageFormat.format(resources.getString("loading.children"), count)
                    : resources.getString("loading.children.unknown"));
        } else {
            cell.setLoadingMessage(null);
        }
        updateSpin();
    }

    private void updateSpin() {
        boolean inWindow = getScene() != null;
        if (spinner.isVisible() && inWindow) {
            spin.play();
        } else {
            spin.stop();
        }
    }

    /** The defined dot: the item's definition status, as far as the control shows it. */
    private void updateDefinedMark() {
        ConceptNavigatorTreeItem treeItem = getConcept();
        pseudoClassStateChanged(DEFINED_PSEUDO_CLASS,
                treeItem != null && treeItem.isDefined() && treeView.isShowDefinitionStatus());
    }

    /** What the store says of the item's concept: its name, its marks, and whether it has children. */
    private void showContent(ConceptNavigatorTreeItem treeItem) {
        disclosurePane.pseudoClassStateChanged(LEAF_PSEUDO_CLASS, treeItem.isLeaf());
        disclosureIconRegion.getStyleClass().setAll("icon", treeItem.isLeaf() ? "leaf" : "disclosure");
        conceptLabel.setText(treeItem.getValue() != null ? getDescription(treeItem.getValue().nid()) : "");
        updateDefinedMark();
        updateMultiParentMark();
    }

    /** The alternate-parents tree: the item's multiple parents, as far as the control shows them. */
    private void updateMultiParentMark() {
        ConceptNavigatorTreeItem treeItem = getConcept();
        treePane.setVisible(treeItem != null && treeItem.isMultiParent() && treeView.isShowMultipleParents());
    }

    /**
     * Marks the row of the control's active component (see concept-navigator.css), and shows the
     * identicon in full colour on that row, the hovered row and the selected row; faded and
     * desaturated on every other row.
     */
    private void updateEmphasis() {
        boolean hovered = cell.isHover();
        boolean selected = cell.isSelected();
        boolean navigatorFocused = treeView.isFocusInside();
        EntityFacade activeComponent = treeView.getActiveComponent();
        ConceptNavigatorTreeItem treeItem = getConcept();
        boolean active = activeComponent != null && treeItem != null && treeItem.getValue() != null
                && activeComponent.nid() == treeItem.getValue().nid();
        pseudoClassStateChanged(ACTIVE_COMPONENT_PSEUDO_CLASS, active);
        boolean emphasized = hovered || (selected && navigatorFocused) || active;
        Identicon.setMuted(identicon, !emphasized);
    }

    void updateTooltip() {
        conceptNavigatorTooltip.updateTooltip(
                conceptLabel.lookup(".text") instanceof Text labelledText ? labelledText.getText() : null,
                getConcept().getValue() != null ? getDescription(getConcept().getValue().nid()) : "",
                getConcept().isDefined() && treeView.isShowDefinitionStatus());
    }

    /**
     * Draws the trail of ancestors of the concept once the pointer has stayed on this tile for the
     * control's activation time, whether or not the navigator has focus.
     */
    private void startLongHover(ConceptNavigatorTreeItem treeItem) {
        boolean selectionShown = treeView.isFocusInside()
                && treeView.getSelectionModel().getSelectedItem() == treeItem;
        if (selectionShown || treeViewSkin.isMultipleSelectionByBoundingBox()) {
            // the selected row already shows its own trail, and a dragging event marks the rows itself
            return;
        }
        hoverTransition = new PauseTransition(new Duration(treeView.getActivation()));
        hoverTransition.setOnFinished(_ -> {
            treeViewSkin.hoverAllAncestors(treeItem);
            longHovered = true;
        });
        hoverTransition.playFromStart();
    }

    /** Removes the trail, or stops waiting to draw it: the pointer left this tile, or the tile shows another concept. */
    private void endLongHover() {
        stopHoverTransition();
        if (longHovered) {
            longHovered = false;
            treeViewSkin.unhoverAllItems();
        }
    }

    void stopHoverTransition() {
        if (hoverTransition != null) {
            hoverTransition.stop();
            hoverTransition = null;
        }
    }

    void cleanup() {
        setConcept(null);
    }

    /**
     * return the description of a nid
     * @param nid the nid of the concept
     * @return a string
     */
    private String getDescription(long nid) {
        return treeView.getNavigator().getViewCalculator().getDescriptionTextOrNid(nid);
    }
}
