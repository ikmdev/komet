package dev.ikm.komet.kview.controls.skin;

import dev.ikm.komet.framework.dnd.KometClipboard;
import dev.ikm.komet.framework.dnd.KonceptDragGlyph;
import dev.ikm.tinkar.common.service.TinkExecutor;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.events.EvtBus;
import dev.ikm.tinkar.events.EvtBusFactory;
import dev.ikm.tinkar.events.Subscriber;
import dev.ikm.komet.framework.events.appevents.RefreshCalculatorCacheEvent;
import dev.ikm.komet.kview.controls.ConceptNavigatorTreeItem;
import dev.ikm.komet.kview.controls.ConceptNavigatorUtils;
import dev.ikm.komet.kview.controls.ConceptTile;
import dev.ikm.komet.kview.controls.InvertedTree;
import dev.ikm.komet.kview.controls.KLConceptNavigatorControl;
import dev.ikm.komet.kview.controls.KLConceptNavigatorTreeCell;
import dev.ikm.komet.kview.controls.MultipleSelectionContextMenu;
import dev.ikm.komet.kview.controls.SingleSelectionContextMenu;
import dev.ikm.tinkar.common.flow.FlowSubscriber;
import dev.ikm.tinkar.common.id.Nid;
import dev.ikm.tinkar.common.id.PublicId;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.EntityFacade;
import dev.ikm.tinkar.terms.ProxyFactory;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.Observable;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.ScrollToEvent;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.skin.TreeViewSkin;
import javafx.scene.control.skin.VirtualFlow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Scale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static dev.ikm.tinkar.events.FrameworkTopics.CALCULATOR_CACHE_TOPIC;
import static dev.ikm.komet.kview.controls.ConceptNavigatorTreeItem.STATE;
import static dev.ikm.komet.kview.controls.ConceptNavigatorTreeItem.PS_STATE;

/**
 * <p>Custom skin implementation for the {@link KLConceptNavigatorControl} control.
 * Uses a {@link ConceptFacade} as the type of the value contained within all the
 * {@link ConceptNavigatorTreeItem} in this treeView.
 * <p>Besides rendering of the {@link KLConceptNavigatorTreeCell} cells,
 * this implementation also takes care of adding a floating header on top of the treeView,
 * a dragging box that allows dragging multiple cells, which are added to the cell as extra nodes
 * and rendered accordingly during the {@link #layoutChildren(double, double, double, double)} pass.
 * <p>The treeView allows for multiple selection of treeItems, which can be done by Ctrl/Cmd+mouse clicking
 * or by mouse dragging. The boolean properties {@link #multipleSelectionByClickingProperty} and
 * {@link #multipleSelectionByBoundingBoxProperty} are set accordingly, to differentiate the origin of
 * the selection. For the former, the treeView selectionModel contains the actual selection of items, but for
 * the latter, there is no real selection, and the selected items have to be found directly in the treeView from
 * the intersection of the dragging box with the treeCells of the treeView.</p>
 * <p>During the drag gesture, an image of the {@link ConceptTile} of each selected item is combined
 * to create the {@link Dragboard#setDragView(Image) dragView}.
 * <p>Two context menus are created, based on single or multiple selection.</p>
 * <p>The ancestors of the first visible concept are pinned on top of the treeView, with a
 * {@link PinnedAncestorsPane}, so they are known at any scroll position.</p>
 */
public class KLConceptNavigatorTreeViewSkin extends TreeViewSkin<ConceptFacade> {

    private static final Logger LOG = LoggerFactory.getLogger(KLConceptNavigatorTreeViewSkin.class);

    private static final PseudoClass MULTIPLE_SELECTION_PSEUDO_CLASS = PseudoClass.getPseudoClass("multiple");

    private final Label header;
    private final KLConceptNavigatorControl treeView;
    private ConceptNavigatorVirtualFlow virtualFlow;
    private final Path draggingBox;
    private final PinnedAncestorsPane pinnedAncestors;
    private ConceptNavigatorTreeItem scrollTarget;
    /** Whether any item carries the active component's trail, so it is only cleared when there is one. */
    private boolean activeTrailShown;
    private Group sheet;
    private double x, y;
    private double xMin, yMin, xMax, yMax;

    private final List<ConceptNavigatorTreeItem> draggedItems = new ArrayList<>();
    private final Map<ConceptNavigatorTreeItem, WritableImage> imageMap = new HashMap<>();

    private MultipleSelectionContextMenu multipleSelectionContextMenu;
    private SingleSelectionContextMenu singleSelectionContextMenu;
    private boolean isScrollBarDragging;
    private final BooleanProperty highlighted = new SimpleBooleanProperty() {
        @Override
        protected void invalidated() {
            // install/uninstall event filter to the scene that holds the control
            Scene scene = treeView.getScene();
            if (scene != null) {
                scene.removeEventFilter(MouseEvent.MOUSE_PRESSED, eventFilter);
                if (get()) {
                    scene.addEventFilter(MouseEvent.MOUSE_PRESSED, eventFilter);
                }
            }
        }
    };
    private final ModifiedEntitySubscriber modifiedEntitySubscriber;
    private final javafx.util.Subscription liveSubscription;
    private final EventHandler<MouseEvent> eventFilter;

    /**
     * <p>Creates a {@link KLConceptNavigatorTreeViewSkin} instance.
     * <p>Creates the floating header and the dragging box instances.</p>
     * <p>Installs the listener for item selection by clicking.</p>
     * <p>Installs the event filters for rendering the dragging box and for item selection by dragging.</p>
     * <p>Installs the context menus.</p>
     *
     * @param treeView The control that this skin should be installed onto
     */
    public KLConceptNavigatorTreeViewSkin(KLConceptNavigatorControl treeView) {
        super(treeView);
        this.treeView = treeView;

        header = new Label();
        header.getStyleClass().add("concept-header");
        header.textProperty().bind(treeView.headerProperty());
        header.visibleProperty().bind(header.textProperty().isNotEmpty());
        header.managedProperty().bind(header.visibleProperty());

        draggingBox = new Path();
        draggingBox.getStyleClass().add("dragging-box");
        draggingBox.visibleProperty().bind(Bindings.isNotEmpty(draggingBox.getElements()));
        draggingBox.setManaged(false);

        Rectangle clip = new Rectangle();
        clip.yProperty().bind(header.heightProperty());
        clip.xProperty().bind(virtualFlow.layoutXProperty());
        clip.yProperty().bind(virtualFlow.layoutYProperty());
        clip.widthProperty().bind(virtualFlow.widthProperty());
        clip.heightProperty().bind(virtualFlow.heightProperty());
        draggingBox.setClip(clip);
        pinnedAncestors = new PinnedAncestorsPane(treeView, virtualFlow);
        virtualFlow.setOnLayout(this::updatePinnedAncestors);
        getChildren().addAll(header, pinnedAncestors, draggingBox);

        // The pinned ancestors cover the top of the virtual flow: an item that is scrolled to the top
        // has to be moved below them, once the virtual flow has it in place
        treeView.addEventHandler(ScrollToEvent.scrollToTopIndex(), e -> {
            if (treeView.getTreeItem(e.getScrollTarget()) instanceof ConceptNavigatorTreeItem item) {
                scrollTarget = item;
                virtualFlow.requestLayout();
            }
        });

        ObservableList<TreeItem<ConceptFacade>> selectedItems = treeView.getSelectionModel().getSelectedItems();
        selectedItems.addListener((ListChangeListener<TreeItem<ConceptFacade>>) c -> {
            boolean multiple = selectedItems.size() > 1;
            setMultipleSelectionByClicking(multiple);
            if (multiple) {
                unhoverAllItems();
                unselectAllItems();
            }
            setupMultipleContextMenu(selectedItems.stream().map(TreeItem::getValue).toList());
            while (c.next()) {
                if (c.wasAdded()) {
                    pseudoClassStateChanged(MULTIPLE_SELECTION_PSEUDO_CLASS, true);
                    for (TreeItem<ConceptFacade> item : c.getAddedSubList()) {
                        ConceptNavigatorTreeItem model = (ConceptNavigatorTreeItem) item;
                        model.setHighlighted(false);
                        getCellForTreeItem(model).ifPresent(cell -> {
                            if (cell.getGraphic() instanceof ConceptTile tile) {
                                WritableImage image = ConceptNavigatorUtils.getTileSnapshot(tile);
                                if (image != null) {
                                    imageMap.put(model, image);
                                }
                            }
                        });
                    }
                } else if (c.wasRemoved()) {
                    for (TreeItem<ConceptFacade> item : c.getRemoved()) {
                        imageMap.remove((ConceptNavigatorTreeItem) item);
                    }
                }
            }
            pseudoClassStateChanged(MULTIPLE_SELECTION_PSEUDO_CLASS, multiple);
        });
        treeView.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                if (isMultipleSelectionByBoundingBox() &&
                        !new Rectangle2D(xMin, yMin, xMax - xMin, yMax - yMin).contains(e.getSceneX(), e.getSceneY())) {
                    setMultipleSelectionByBoundingBox(false);
                }
                x = e.getX();
                y = e.getY();
            }
        });
        treeView.addEventFilter(MouseEvent.MOUSE_DRAGGED, e -> {
            Point2D point = getSheet().sceneToLocal(new Point2D(e.getSceneX(), e.getSceneY()));
            if (e.getButton() == MouseButton.PRIMARY && isDraggingAllowed() &&
                    draggedItems.isEmpty() && !isMultipleSelectionByClicking() &&
                    getSheet().contains(point) && !isScrollBarDragging) {
                setMultipleSelectionByBoundingBox(true);
                getSheet().setMouseTransparent(true);
                double newX = e.getX();
                double newY = e.getY();
                double x0 = Math.min(newX, x), y0 = Math.min(newY, y);
                double x1 = Math.max(newX, x), y1 = Math.max(newY, y);
                draggingBox.getElements().setAll(new MoveTo(x0, y0), new LineTo(x1, y0), new LineTo(x1, y1), new LineTo(x0, y1), new ClosePath());
                e.consume();
            }
        });
        treeView.addEventFilter(MouseEvent.MOUSE_RELEASED, e -> {
            if (isMultipleSelectionByBoundingBox()) {
                prepareDrag();
                if (draggedItems.isEmpty()) {
                    setMultipleSelectionByBoundingBox(false);
                }
                e.consume();
            }
        });

        treeView.addEventFilter(MouseEvent.DRAG_DETECTED, e -> {
            if (isMultipleSelectionByClicking()) {
                draggedItems.clear();
                draggedItems.addAll(selectedItems.stream()
                        .map(ConceptNavigatorTreeItem.class::cast)
                        .toList());
            }
            if (!draggedItems.isEmpty()) {
                List<UUID[]> list = draggedItems.stream()
                        .filter(i -> i.getValue() != null && i.getValue().publicId() != null)
                        .map(i -> i.getValue().publicId().asUuidArray())
                        .toList();
                Dragboard dragboard = getSkinnable().startDragAndDrop(TransferMode.COPY_OR_MOVE);
                ClipboardContent clipboardContent = new ClipboardContent();
                clipboardContent.put(KLConceptNavigatorTreeCell.CONCEPT_NAVIGATOR_DRAG_FORMAT,
                        KometClipboard.encodeUuidArrays(list));
                // Also advertise the standard multi-concept format (ike-issues#854) so any target —
                // the assistant compose box, another list — can read all dragged concepts, not just
                // the navigator's own format.
                long[] nids = draggedItems.stream()
                        .filter(i -> i.getValue() != null && i.getValue().publicId() != null)
                        .mapToLong(i -> i.getValue().nid())
                        .toArray();
                KometClipboard.putConcepts(clipboardContent, nids);
                dragboard.setContent(clipboardContent);
                // The canonical multi-concept glyph — the lead concept's pill with a count badge —
                // built from identity, so a many-concept drag reads as one koncept glyph rather than
                // a composite of tile snapshots (ike-issues#854). A count of 1 shows no badge. Falls
                // back to the tile-composite snapshot only when no concept resolves.
                draggedItems.stream()
                        .filter(i -> i.getValue() != null && i.getValue().publicId() != null)
                        .findFirst()
                        .ifPresentOrElse(
                                lead -> KonceptDragGlyph.setMultiDragView(dragboard, lead.getValue().nid(),
                                        treeView.getNavigator().getViewCalculator(), list.size()),
                                () -> dragboard.setDragView(createSnapshot()));
                e.consume();
            }
        });
        // Keep the tree's selection after a drag ends — the user may drag the same set again or act
        // on it (ike-issues#854). Only the transient bounding-box gesture mode is cleared; the
        // clicking-mode flag stays consistent with the selection size via the selection listener.
        treeView.setOnDragDone(_ -> setMultipleSelectionByBoundingBox(false));

        // External drag and drop
        treeView.setOnDragOver(event -> {
            if (getDraggedConcept(event.getDragboard()) != null) {
                event.acceptTransferModes(TransferMode.COPY_OR_MOVE);
            }
            event.consume();
        });

        treeView.setOnDragDropped(event -> {
            ConceptFacade conceptFacade = getDraggedConcept(event.getDragboard());
            if (conceptFacade != null) {
                InvertedTree.ConceptItem parentConceptItem = new InvertedTree.ConceptItem(-1, conceptFacade.nid(), "");
                expandAndSelectConcept(parentConceptItem);
                event.setDropCompleted(true);
                treeView.unhighlightConceptsWithDelay();
                highlighted.set(false);
            }
            event.consume();
        });

        ScrollBar verticalBar = (ScrollBar) treeView.lookup(".scroll-bar:vertical");
        verticalBar.skinProperty().addListener(new InvalidationListener() {
            @Override
            public void invalidated(Observable observable) {
                if (verticalBar.getSkin() != null) {
                    StackPane thumb = (StackPane) verticalBar.lookup(".thumb");
                    thumb.addEventHandler(MouseEvent.MOUSE_PRESSED, _ -> isScrollBarDragging = false);
                    thumb.addEventHandler(MouseEvent.MOUSE_DRAGGED, _ -> isScrollBarDragging = true);
                    thumb.addEventHandler(MouseEvent.MOUSE_RELEASED, _ -> isScrollBarDragging = false);
                    verticalBar.skinProperty().removeListener(this);
                }
            }
        });

        treeView.getSelectionModel().selectedItemProperty()
                .subscribe(item -> setupSingleContextMenu((ConceptNavigatorTreeItem) item));
        treeView.setOnContextMenuRequested(e -> {
            if (selectedItems.isEmpty() && draggedItems.isEmpty()) {
                return;
            }
            if (selectedItems.size() < 2 && draggedItems.size() < 2) {
                singleSelectionContextMenu.show(treeView.getScene().getWindow(), e.getScreenX(), e.getScreenY());
            } else if (multipleSelectionContextMenu != null) {
                multipleSelectionContextMenu.show(treeView.getScene().getWindow(), e.getScreenX(), e.getScreenY());
            }
            e.consume();
        });

        modifiedEntitySubscriber = new ModifiedEntitySubscriber();
        Entity.provider().addSubscriberWithWeakReference(modifiedEntitySubscriber.getFlowSubscriber());
        // The event bus outlives the tree; subscribed only while the tree is live, it does not keep a closed
        // window's navigator (and the journal it is on) reachable.
        liveSubscription = dev.ikm.komet.framework.settings.KonceptGlyphSettings.liveFor(treeView)
                .subscribe(modifiedEntitySubscriber::follow);

        // Clicking anywhere, unhighlights any item from the treeView
        eventFilter = _ -> {
            treeView.unhighlightConceptsWithDelay();
            highlighted.set(false);
        };
    }

    /**
     * Resolves the concept being dragged onto the navigator, regardless of which drag source
     * produced the dragboard. Concepts dragged from the nextgen concept window arrive as a
     * {@link KometClipboard#KOMET_CONCEPT_PROXY} XML fragment, while identicons dragged from the
     * Standard view arrive as a {@link KometClipboard#COMPONENT_DRAG_FORMAT} encoded public id.
     * Non-concept components (semantics, patterns) resolve to {@code null} and are not accepted.
     *
     * @param dragboard the dragboard of the current drag-and-drop gesture
     * @return the dragged {@link ConceptFacade}, or {@code null} if the dragboard does not carry a concept
     */
    private ConceptFacade getDraggedConcept(Dragboard dragboard) {
        if (dragboard.hasContent(KometClipboard.KOMET_CONCEPT_PROXY)) {
            return ProxyFactory.fromXmlFragment((String) dragboard.getContent(KometClipboard.KOMET_CONCEPT_PROXY));
        }
        if (dragboard.hasContent(KometClipboard.COMPONENT_DRAG_FORMAT)) {
            PublicId publicId = KometClipboard.decodePublicId((String) dragboard.getContent(KometClipboard.COMPONENT_DRAG_FORMAT));
            return EntityHandle.get(publicId).asConcept().map(ConceptFacade.class::cast).orElse(null);
        }
        return null;
    }

    /**
     * Boolean read-only property that is set to true if the user selects multiple items of the treeView
     * by mouse dragging
     */
    private final ReadOnlyBooleanWrapper multipleSelectionByBoundingBoxProperty = new ReadOnlyBooleanWrapper(this, "multipleSelectionByBoundingBox") {
        @Override
        protected void invalidated() {
            if (get()) {
                getSkinnable().getSelectionModel().clearSelection();
            } else {
                cancelDrag();
            }
        }
    };

    public final ReadOnlyBooleanProperty multipleSelectionByBoundingBoxProperty() {
        return multipleSelectionByBoundingBoxProperty.getReadOnlyProperty();
    }

    public final boolean isMultipleSelectionByBoundingBox() {
        return multipleSelectionByBoundingBoxProperty.get();
    }

    private void setMultipleSelectionByBoundingBox(boolean b) {
        multipleSelectionByBoundingBoxProperty.set(b);
    }

    /**
     * Boolean read-only property that is set to true if the user selects multiple items of the treeView
     * by mouse clicking
     */
    private final ReadOnlyBooleanWrapper multipleSelectionByClickingProperty = new ReadOnlyBooleanWrapper(this, "multipleSelectionByClicking") {
        @Override
        protected void invalidated() {
            if (!get()) {
                draggedItems.clear();
            }
        }
    };

    public final ReadOnlyBooleanProperty multipleSelectionByClickingProperty() {
        return multipleSelectionByClickingProperty.getReadOnlyProperty();
    }

    public final boolean isMultipleSelectionByClicking() {
        return multipleSelectionByClickingProperty.get();
    }

    private void setMultipleSelectionByClicking(boolean value) {
        multipleSelectionByClickingProperty.set(value);
    }

    /**
     * Boolean field that is set from the {@link ConceptTile}, to allow or deny a drag event with
     * the dragging box, in case the drag event will be taken care directly by the tile itself.
     */
    private boolean draggingAllowed = true;

    public final boolean isDraggingAllowed() {
        return draggingAllowed;
    }

    public final void setDraggingAllowed(boolean value) {
        draggingAllowed = value;
    }

    /**
     * <p>Whenever the selected item in the tree view changes, this method allows for updating
     * the selected state of this item and all its ancestors.
     *
     * @param child the selected {@link ConceptNavigatorTreeItem} for which its ancestors
     *              have to be selected too.
     * @see STATE#SELECTED
     */
    public void selectAllAncestors(ConceptNavigatorTreeItem child) {
        markAllAncestors(child, STATE.SELECTED);
    }

    /**
     * <p>Whenever the long-hovered item in the tree view changes, this method allows for updating
     * the long-hovered state of this item and all its ancestors.
     *
     * @param child the long-hovered {@link ConceptNavigatorTreeItem} for which its ancestors
     *              have to be long-hovered too.
     * @see STATE#LONG_HOVER
     */
    public void hoverAllAncestors(ConceptNavigatorTreeItem child) {
        markAllAncestors(child, STATE.LONG_HOVER);
    }

    /**
     * <p>Whenever the selected item in the tree view changes, or there is no selection, this method
     * removes the selected state of this item and all its siblings and ancestors.
     *
     * @see STATE#SELECTED
     */
    public void unselectAllItems() {
        unmarkAllItems(STATE.SELECTED);
    }

    /**
     * <p>Whenever the long-hovered item in the tree view changes, or there is no long-hovered item, this method
     * removes the long-hovered state of this item and all its siblings and ancestors.
     *
     * @see STATE#LONG_HOVER
     */
    public void unhoverAllItems() {
        unmarkAllItems(STATE.LONG_HOVER);
    }

    /**
     * <p>Draws the trail of the control's active component: the connecting lines and ancestor
     * outlines, from every loaded item of that component up to the root. Called whenever the
     * active component changes or the tree shows different items, it first removes the trail
     * that was drawn before.
     *
     * @see KLConceptNavigatorControl#activeComponentProperty()
     * @see STATE#ACTIVE
     */
    public void refreshActiveTrail() {
        if (activeTrailShown) {
            unmarkAllItems(STATE.ACTIVE);
            activeTrailShown = false;
        }
        EntityFacade activeComponent = treeView.getActiveComponent();
        if (activeComponent == null || treeView.getRoot() == null) {
            return;
        }
        List<ConceptNavigatorTreeItem> activeItems = new ArrayList<>();
        ConceptNavigatorUtils.iterateTree((ConceptNavigatorTreeItem) treeView.getRoot(), model -> {
            if (model.getValue() != null && model.getValue().nid() == activeComponent.nid()) {
                activeItems.add(model);
            }
        });
        activeItems.forEach(item -> markAllAncestors(item, STATE.ACTIVE));
        activeTrailShown = !activeItems.isEmpty();
    }

    /**
     * {@inheritDoc}
     **/
    @Override
    protected VirtualFlow<TreeCell<ConceptFacade>> createVirtualFlow() {
        virtualFlow = new ConceptNavigatorVirtualFlow();
        return virtualFlow;
    }

    /**
     * {@inheritDoc}
     * Overridden to take care of the floating header, if visible.
     */
    @Override
    protected void layoutChildren(double contentX, double contentY, double contentWidth, double contentHeight) {
        if (header.isVisible()) {
            double titleHeight = header.prefHeight(contentWidth);
            super.layoutChildren(contentX, contentY + titleHeight, contentWidth, contentHeight - titleHeight);
            header.resizeRelocate(contentX, contentY, contentWidth, titleHeight);
        } else {
            super.layoutChildren(contentX, contentY, contentWidth, contentHeight);
        }
    }

    /**
     * <p>After each layout pass of the virtual flow, finds the ancestors to pin for the new scroll position.
     * <p>If the layout pass follows a request to scroll to an item, the item is at the top of the virtual flow,
     * where its own pinned ancestors cover it. In that case, the virtual flow is scrolled back, until
     * the item shows up right below them.
     */
    private void updatePinnedAncestors() {
        pinnedAncestors.update();
        if (scrollTarget == null) {
            return;
        }
        ConceptNavigatorTreeItem target = scrollTarget;
        scrollTarget = null;
        // the first pass relies on the estimated height of the pinned ancestors of the item, and
        // the second one on the actual height, once these are pinned
        for (int i = 0; i < 2; i++) {
            boolean estimated = i == 0;
            getCellForTreeItem(target).ifPresent(cell -> {
                double top = virtualFlow.sceneToLocal(cell.localToScene(0, 0)).getY();
                double height = estimated ? pinnedAncestors.getHeightFor(target) :
                        pinnedAncestors.covers(cell) ? pinnedAncestors.getHeight() : 0;
                if (height - top >= 0.5) {
                    virtualFlow.scrollPixels(top - height);
                    pinnedAncestors.update();
                }
            });
        }
    }

    /**
     * Gets the group node of the virtual flow, which contains the actual {@link KLConceptNavigatorTreeCell cells}.
     *
     * @return the {@link Group} node with cells.
     */
    private Group getSheet() {
        if (sheet == null) {
            sheet = (Group) virtualFlow.lookup(".sheet");
        }
        return sheet;
    }

    /**
     * <p>Gets a {@link Stream<KLConceptNavigatorTreeCell>} of the cells found in the virtual flow.
     *
     * @return a {@link Stream<KLConceptNavigatorTreeCell>}
     */
    private Stream<KLConceptNavigatorTreeCell> getConceptNavigatorTreeCellStream() {
        return getSheet().getChildren().stream()
                .filter(KLConceptNavigatorTreeCell.class::isInstance)
                .map(KLConceptNavigatorTreeCell.class::cast);
    }

    /**
     * <p>Traverse all the {@link KLConceptNavigatorTreeCell cells} and stop any hovering animation,
     * and iterate over the whole tree, from root to bottom, to reset the range of bits related
     * to the passed {@link STATE}.
     *
     * @param state the selected or long-hovered {@link STATE}
     */
    private void unmarkAllItems(STATE state) {
        getConceptNavigatorTreeCellStream().forEach(ConceptNavigatorHelper::unselectItem);
        pinnedAncestors.getCellStream().forEach(ConceptNavigatorHelper::unselectItem);
        // iterateTree visits the root's descendants only; the root carries marks too when it is shown.
        ConceptNavigatorTreeItem root = (ConceptNavigatorTreeItem) getSkinnable().getRoot();
        PS_STATE.clearBitsRange(root.getBitSet(), state);
        ConceptNavigatorUtils.iterateTree(root, model -> PS_STATE.clearBitsRange(model.getBitSet(), state));
        // Every item was reset, so every cell that shows one is dirty. Looking up the cell of each item
        // instead searches the cells once per item, on every hover, which stalls a tree with a long branch.
        getConceptNavigatorTreeCellStream().filter(cell -> cell.getTreeItem() != null).forEach(ConceptNavigatorHelper::markCellDirty);
        pinnedAncestors.getCellStream().filter(cell -> cell.getTreeItem() != null).forEach(ConceptNavigatorHelper::markCellDirty);
        virtualFlow.requestLayout();
    }

    /**
     * <p>Traverse the tree view, starting from the given {@link ConceptNavigatorTreeItem}, up to its siblings
     * and ancestors, and for each item, set the bits of bitSet that relate to the passed {@link STATE}.
     *
     * @param child the starting {@link ConceptNavigatorTreeItem}
     * @param state the selected or long-hovered {@link STATE}
     */
    private void markAllAncestors(ConceptNavigatorTreeItem child, STATE state) {
        if (state != STATE.ACTIVE && isMultipleSelectionByClicking()) {
            return;
        }
        ConceptNavigatorTreeItem model = child;
        while (model != null) {
            // for each ancestor (including starting one)
            if (model == child) {
                if (state == STATE.LONG_HOVER) {
                    // mark current item as long-hovered
                    model.getBitSet().set(PS_STATE.LONG_HOVER.getBit());
                }
            } else {
                // mark ancestor as selected/long-hovered/active
                model.getBitSet().set(PS_STATE.border(state).getBit());
            }
            // show curved-line
            model.getBitSet().set(PS_STATE.curvedLine(state).getBit());
            markCellDirty(model);

            int level = getSkinnable().getTreeItemLevel(model) - 2;
            if (level >= 0) {
                // for each previous sibling of this ancestor:
                ConceptNavigatorTreeItem previousSibling = (ConceptNavigatorTreeItem) model.previousSibling();
                while (previousSibling != null) {
                    // and all expanded descendants if these are expanded
                    applyPseudoClassState(previousSibling, state, level);
                    previousSibling = (ConceptNavigatorTreeItem) previousSibling.previousSibling();
                }
            }
            model = (ConceptNavigatorTreeItem) model.getParent();
        }
        virtualFlow.requestLayout();

        // debug:
//        ConceptNavigatorUtils.printTree(treeView, (ConceptNavigatorTreeItem) getSkinnable().getRoot(), false);
    }

    /**
     * <p>Recursive method that traverses a {@link ConceptNavigatorTreeItem} and, if is expanded, its children,
     * from top to bottom, setting the bits of bitSet that relate to the passed {@link STATE} at a
     * given indentation level.
     *
     * @param item  a {@link ConceptNavigatorTreeItem}
     * @param state the selected or long-hovered {@link STATE}
     * @param level the indentation level
     */
    private void applyPseudoClassState(ConceptNavigatorTreeItem item, STATE state, int level) {
        item.getBitSet().set(PS_STATE.line(state).getBit() + level);
        markCellDirty(item);
        if (item.isExpanded()) {
            item.getChildren().forEach(i -> applyPseudoClassState((ConceptNavigatorTreeItem) i, state, level));
        }
    }

    /**
     * <p>Convenience method to mark dirty the {@link KLConceptNavigatorTreeCell} that contains the passed
     * {@link ConceptNavigatorTreeItem}, if found, to force a call to {@link KLConceptNavigatorTreeCell updateItem}
     * in the next layout pass.
     *
     * @param treeItem a {@link ConceptNavigatorTreeItem}
     */
    private void markCellDirty(ConceptNavigatorTreeItem treeItem) {
        getCellForTreeItem(treeItem).ifPresent(ConceptNavigatorHelper::markCellDirty);
        pinnedAncestors.getCellForTreeItem(treeItem).ifPresent(ConceptNavigatorHelper::markCellDirty);
    }

    /**
     * <p>Finds the {@link KLConceptNavigatorTreeCell} for the passed {@link ConceptNavigatorTreeItem},
     * within the list of current cells in the virtual flow, if any.
     *
     * @param treeItem a {@link ConceptNavigatorTreeItem}
     * @return an optional of {@link KLConceptNavigatorTreeCell}
     */
    private Optional<KLConceptNavigatorTreeCell> getCellForTreeItem(ConceptNavigatorTreeItem treeItem) {
        if (treeItem == null) {
            return Optional.empty();
        }
        return getConceptNavigatorTreeCellStream()
                .filter(cell -> treeItem.equals(cell.getTreeItem()))
                .findFirst();
    }

    /**
     * <p>When the user drags over the {@link KLConceptNavigatorControl}, after drawing the dragging box,
     * iterate over all the cells in the virtual flow, to find out if the dragging box intersects them.
     * <p>For the intersected cells, sets the long-hovered pseudoClass and adds the item of the cell to the list
     * of dragged items.</p>
     * <p>And finds the bounding box of the graphic node (that is, the {@link ConceptTile}) of the affected cells,
     * in order to create a snapshot</p>
     */
    private void prepareDrag() {
        if (draggingBox.getLayoutBounds().getWidth() < 10 || draggingBox.getLayoutBounds().getHeight() < 10) {
            draggingBox.getElements().clear();
            return;
        }
        if (!draggingBox.getElements().isEmpty()) {
            xMin = Double.MAX_VALUE;
            yMin = Double.MAX_VALUE;
            xMax = Double.MIN_VALUE;
            yMax = Double.MIN_VALUE;
            getConceptNavigatorTreeCellStream()
                    .filter(cell -> cell.getGraphic() != null)
                    .filter(cell -> !pinnedAncestors.covers(cell))
                    .forEach(cell -> {
                        Node graphic = cell.getGraphic();
                        Bounds sceneBounds = graphic.localToScene(graphic.getLayoutBounds());
                        Bounds localBounds = getSkinnable().sceneToLocal(sceneBounds);
                        if (draggingBox.intersects(localBounds)) {
                            cell.pseudoClassStateChanged(KLConceptNavigatorTreeCell.LONG_HOVER_PSEUDO_CLASS, true);
                            draggedItems.add((ConceptNavigatorTreeItem) cell.getTreeItem());
                            if (sceneBounds.getMinX() < xMin) {
                                xMin = sceneBounds.getMinX();
                            }
                            if (sceneBounds.getMaxX() > xMax) {
                                xMax = sceneBounds.getMaxX();
                            }
                            if (sceneBounds.getMinY() < yMin) {
                                yMin = sceneBounds.getMinY();
                            }
                            if (sceneBounds.getMaxY() > yMax) {
                                yMax = sceneBounds.getMaxY();
                            }
                        }
                    });
            setupMultipleContextMenu(draggedItems.stream().map(ConceptNavigatorTreeItem::getValue).toList());
            draggingBox.getElements().clear();
        }
    }

    /**
     * <p>Resets the list of dragged items, clears the dragging box, and resets the pseudoClass long-hovered state of the
     * cells in the virtual flow.
     */
    private void cancelDrag() {
        draggedItems.clear();
        draggingBox.getElements().clear();
        getConceptNavigatorTreeCellStream()
                .filter(cell -> cell.getGraphic() != null)
                .forEach(cell -> cell.pseudoClassStateChanged(KLConceptNavigatorTreeCell.LONG_HOVER_PSEUDO_CLASS, false));
        getSheet().setMouseTransparent(false);
    }

    /**
     * <p>Creates a snapshot of the selected items that can be passed to {@link Dragboard#setDragView(Image)}.
     * <p>When selection is done via dragging box, it returns snapshot of the bounding rectangle of the continuous
     * selection of {@link ConceptTile}. But when the selection is done via clicking, since this can be discontinuous,
     * the cached snapshot of each item is added to an {@link ImageView}, and those are grouped into a {@link VBox},
     * from which the snapshot is finally taken.</p>
     *
     * @return a {@link WritableImage} of the selected items
     */
    private WritableImage createSnapshot() {
        SnapshotParameters p = new SnapshotParameters();
        if (isMultipleSelectionByBoundingBox()) {
            Point2D point2D = new Point2D(xMin, yMin);
            point2D = getSheet().sceneToLocal(point2D);
            p.setViewport(new Rectangle2D(point2D.getX(), point2D.getY(), xMax - xMin, yMax - yMin));
            return getSheet().snapshot(p, null);
        } else if (isMultipleSelectionByClicking()) {
            List<ImageView> list = getSkinnable().getSelectionModel().getSelectedItems().stream()
                    .map(item -> {
                        ImageView imageView = new ImageView(imageMap.get((ConceptNavigatorTreeItem) item));
                        imageView.setPreserveRatio(true);
                        return imageView;
                    })
                    .toList();
            VBox box = new VBox();
            box.getChildren().addAll(list);
            double scale = getSkinnable().getScene().getWindow().getOutputScaleY();
            p.setTransform(new Scale(scale, scale));
            p.setFill(Color.TRANSPARENT);
            return box.snapshot(p, null);
        }
        return null;
    }

    /**
     * <p>Sets up the single selection context menu, and uses the selected concept
     * to set an {@link EventHandler<ActionEvent>} for its menu items, based on the
     * {@link KLConceptNavigatorControl#onActionProperty()}, if defined.
     *
     * @param item a {@link ConceptNavigatorTreeItem}
     */
    private void setupSingleContextMenu(ConceptNavigatorTreeItem item) {
        if (singleSelectionContextMenu == null) {
            singleSelectionContextMenu = new SingleSelectionContextMenu();
        }
        if (treeView.getOnAction() != null && item != null) {
            for (KLConceptNavigatorControl.CONTEXT_MENU_ACTION action : KLConceptNavigatorControl.CONTEXT_MENU_ACTION.getSingleActions()) {
                Consumer<ConceptFacade> consumer = treeView.getOnAction().apply(action);
                switch (action) {
                    case SHOW_RELATED_CONCEPTS ->
                            singleSelectionContextMenu.setRelatedByMenuItemAction(item.getRelatedConcepts(), consumer);
                    case OPEN_IN_WORKSPACE -> singleSelectionContextMenu.setWorkspaceMenuItemAction(_ -> {
                        if (consumer != null) {
                            consumer.accept(item.getValue());
                        }
                        resetSelection();
                    });
                    default -> throw new IllegalStateException("Unexpected value: " + action);
                }
            }
        }

        if (treeView.getOnKLAction() != null && item != null) {
            singleSelectionContextMenu.setKLWindowMenuItemAction(windowTitle -> {
                treeView.getOnKLAction().accept(item.getValue(), windowTitle);
            });
        }

        if (treeView.getOnKLDynamicCardAction() != null && item != null) {
            singleSelectionContextMenu.setKLDynamicCardMenuItemAction(windowTitle -> {
                treeView.getOnKLDynamicCardAction().accept(item.getValue(), windowTitle);
            });
        }
    }

    /**
     * <p>Sets up the multiple selection context menu, and uses the list of the selected concepts
     * to set an {@link EventHandler<ActionEvent>} for its different menu items, based on the
     * {@link KLConceptNavigatorControl#onActionProperty()}, if defined.
     *
     * @param items a {@link List<ConceptFacade>}
     */
    private void setupMultipleContextMenu(List<ConceptFacade> items) {
        if (multipleSelectionContextMenu == null) {
            multipleSelectionContextMenu = new MultipleSelectionContextMenu();
        }
        if (treeView.getOnAction() != null) {
            for (KLConceptNavigatorControl.CONTEXT_MENU_ACTION action : KLConceptNavigatorControl.CONTEXT_MENU_ACTION.getMultipleActions()) {
                Consumer<ConceptFacade> consumer = treeView.getOnAction().apply(action);
                final EventHandler<ActionEvent> actionEventEventHandler = _ -> {
                    if (consumer != null) {
                        items.forEach(consumer);
                    }
                    resetSelection();
                };
                switch (action) {
                    case POPULATE_SELECTION ->
                            multipleSelectionContextMenu.setPopulateMenuItemAction(actionEventEventHandler);
                    case SEND_TO_JOURNAL ->
                            multipleSelectionContextMenu.setJournalMenuItemAction(actionEventEventHandler);
                    case SEND_TO_CHAPTER ->
                            multipleSelectionContextMenu.setChapterMenuItemAction(actionEventEventHandler);
                    case COPY -> multipleSelectionContextMenu.setCopyMenuItemAction(actionEventEventHandler);
                    case SAVE_TO_FAVORITES ->
                            multipleSelectionContextMenu.setSaveMenuItemAction(actionEventEventHandler);
                    default -> throw new IllegalStateException("Unexpected value: " + action);
                }
            }
        }
    }

    /**
     * Clears {@link #multipleSelectionByBoundingBoxProperty()} and {@link #multipleSelectionByClickingProperty()},
     * and clears the selection of the treeView.
     */
    private void resetSelection() {
        setMultipleSelectionByBoundingBox(false);
        setMultipleSelectionByClicking(false);
        getSkinnable().getSelectionModel().clearSelection();
    }

    /**
     * <p>Expands and highlights the concept in the treeView, matching both its nid and parent nid.
     *
     * @param conceptItem a {@link dev.ikm.komet.kview.controls.InvertedTree.ConceptItem}
     */
    public void expandAndHighlightConcept(InvertedTree.ConceptItem conceptItem) {
        expandConcept(conceptItem, ExpandGoal.HIGHLIGHT);
    }

    /**
     * <p>Expands and selects the concept in the treeView, matching both its nid and parent nid.
     *
     * @param conceptItem a {@link dev.ikm.komet.kview.controls.InvertedTree.ConceptItem}
     */
    public void expandAndSelectConcept(InvertedTree.ConceptItem conceptItem) {
        expandConcept(conceptItem, ExpandGoal.SELECT);
    }

    /**
     * <p>Brings a row of the concept into view, leaving the selection and the rest of the treeView as
     * they are. A row of the concept that is already in the treeView, under expanded ancestors, is only
     * scrolled to, and only if it is off screen. Otherwise the treeView is expanded along the shorter
     * lineage of the concept, down to its parent.
     * <p>A concept this navigator does not hold is reported to the log only.
     *
     * @param nid the nid of the concept
     */
    public void revealConcept(long nid) {
        if (lock) {
            // wait until running expansion ends before starting a new one
            return;
        }
        List<ConceptNavigatorTreeItem> shown = new ArrayList<>();
        ConceptNavigatorUtils.iterateTree((ConceptNavigatorTreeItem) treeView.getRoot(), item -> {
            if (item.getValue() != null && item.getValue().nid() == nid && treeView.getRow(item) >= 0) {
                shown.add(item);
            }
        });
        if (shown.isEmpty()) {
            expandConcept(new InvertedTree.ConceptItem(-1, nid, ""), ExpandGoal.REVEAL);
        } else {
            scrollToIfHidden(shown.getFirst());
        }
    }

    /** Scrolls to the item unless a cell already shows it, clear of the pinned ancestors. */
    private void scrollToIfHidden(ConceptNavigatorTreeItem item) {
        if (getCellForTreeItem(item).filter(cell -> !pinnedAncestors.covers(cell)).isEmpty()) {
            treeView.scrollTo(treeView.getRow(item));
        }
    }

    /** What an expansion down to a concept ends with. */
    private enum ExpandGoal {
        /** The concept's row is selected; the treeView is collapsed first. */
        SELECT,
        /** The concept's row is highlighted; the treeView is collapsed first. */
        HIGHLIGHT,
        /** The concept's row is brought into view; nothing else in the treeView changes. */
        REVEAL
    }

    private final AtomicInteger counter = new AtomicInteger();
    private boolean lock;

    private void expandConcept(InvertedTree.ConceptItem conceptItem, ExpandGoal goal) {
        if (lock) {
            // wait until running expansion ends before starting a new one
            return;
        }

        if (goal != ExpandGoal.REVEAL) {
            ConceptNavigatorUtils.resetConceptNavigator(treeView);
        }
        List<InvertedTree.ConceptItem> lineage = ConceptNavigatorUtils.findShorterLineage(conceptItem, treeView.getNavigator());
        if (lineage.isEmpty()) {
            // The concept has no lineage to any root visible in this navigator, so it cannot be expanded here
            // (e.g. it is retired and this navigator shows only active concepts). Investigate its state and report
            // it gracefully, rather than dispatching an expansion that would fail (and leave the navigator locked).
            // Only an explicit "select" gesture notifies the user; a passive long-hover or a reveal that follows
            // the active component is reported to the log only, to avoid notification spam.
            reportConceptNotDisplayed(conceptItem, goal == ExpandGoal.SELECT);
            return;
        }
        TinkExecutor.threadPool().execute(() -> {
            lock = true;
            counter.set(0);
            expandAncestor(lineage, (ConceptNavigatorTreeItem) treeView.getRoot(), goal);
        });
    }

    /**
     * <p>Handles the case where a concept could not be placed in the navigator's hierarchy. Investigates the
     * state of the concept (off the JavaFX Application Thread, as it reads from the datastore), logs a diagnostic,
     * and, when {@code notifyUser} is set and a handler is registered, surfaces a user-facing message via
     * {@link KLConceptNavigatorControl#onConceptNavigationFailedProperty()}.
     * @param conceptItem the {@link dev.ikm.komet.kview.controls.InvertedTree.ConceptItem} that failed to display
     * @param notifyUser whether to surface a user-facing message, in addition to logging the diagnostic
     */
    private void reportConceptNotDisplayed(InvertedTree.ConceptItem conceptItem, boolean notifyUser) {
        long nid = conceptItem.childNid();
        TinkExecutor.threadPool().execute(() -> {
            ConceptNavigatorUtils.ConceptDisplayDiagnosis diagnosis =
                    ConceptNavigatorUtils.investigateUndisplayableConcept(nid, treeView.getNavigator());
            LOG.warn("Concept (nid={}) could not be displayed in the Concept Navigator. {}", nid, diagnosis.detail());

            BiConsumer<ConceptFacade, String> handler = treeView.getOnConceptNavigationFailed();
            if (notifyUser && handler != null) {
                ConceptFacade facade = EntityHandle.get(nid).asConcept().orElse(null);
                Platform.runLater(() -> handler.accept(facade, diagnosis.summary()));
            }
        });
    }

    private void expandAncestor(List<InvertedTree.ConceptItem> lineage, ConceptNavigatorTreeItem parent, ExpandGoal goal) {
        int i = counter.get();
        // A reveal stops at the concept's row: it does not open the concept itself.
        boolean expand = goal != ExpandGoal.REVEAL || i < lineage.size() - 1;
        ConceptNavigatorTreeItem item = getItemAndExpand(lineage, parent, i, expand);
        if (item != null) {
            if (i < lineage.size() - 1) {
                processAncestor(lineage, goal, i, item);
            } else {
                processItem(item, goal);
            }
        } else {
            lock = false;
        }
    }

    private void processAncestor(List<InvertedTree.ConceptItem> lineage, ExpandGoal goal, int i, ConceptNavigatorTreeItem item) {
        if (item.getChildren() != null) {
            // direct parent of item
            if (i == lineage.size() - 2 && goal != ExpandGoal.REVEAL) { // select and scroll to parent, so it stays visible on top of the treeView
                Platform.runLater(() -> {
                    treeView.getSelectionModel().select(item);
                    treeView.scrollTo(treeView.getSelectionModel().getSelectedIndex());
                    treeView.getSelectionModel().clearSelection();
                });
            }

            // run next iteration
            counter.getAndIncrement();
            expandAncestor(lineage, item, goal);
        } else {
            lock = false;
        }
    }

    private void processItem(ConceptNavigatorTreeItem item, ExpandGoal goal) {
        // finally, we reached the item: select it, highlight it or just bring it into view
        Platform.runLater(() -> {
            if (goal == ExpandGoal.REVEAL) {
                scrollToIfHidden(item);
                lock = false;
                return;
            }
            treeView.getSelectionModel().select(item);
            int index = treeView.getSelectionModel().getSelectedIndex();
            // check if the item is visible, and not covered by the pinned ancestors
            if (getCellForTreeItem(item).filter(cell -> !pinnedAncestors.covers(cell)).isEmpty()) {
                // else scroll to it (in case of a long list of previous siblings)
                treeView.scrollTo(index);
            }
            item.setViewLineage(false);
            if (goal == ExpandGoal.HIGHLIGHT) {
                treeView.getSelectionModel().clearSelection();
                item.setHighlighted(true);
                highlighted.set(true);
            }
            lock = false;
        });
    }

    private ConceptNavigatorTreeItem getItemAndExpand(List<InvertedTree.ConceptItem> lineage, ConceptNavigatorTreeItem parent, int i,
                                                      boolean expand) {
        long parentNid = lineage.get(i).nid();
        long nid = lineage.get(i).childNid();
        ConceptNavigatorTreeItem item = (ConceptNavigatorTreeItem) parent.getChildren().stream()
                .filter(c -> c.getValue().nid() == nid)
                .findFirst()
                .orElse(ConceptNavigatorHelper.getConceptNavigatorTreeItem(treeView, nid, parentNid));
        if (item == null) {
            lock = false;
            return null;
        }
        if (!expand) {
            return item;
        }
        if (item.getChildren().isEmpty()) {
            try {
                Future<Boolean> booleanFuture = ConceptNavigatorHelper.fetchChildrenTask(treeView, item);
                if (booleanFuture != null) {
                    booleanFuture.get();
                    // LOG error
                }
            } catch (InterruptedException | ExecutionException e) {
                throw new RuntimeException(e);
            }
        }
        Platform.runLater(() -> item.setExpanded(true));
        return item;
    }

    /**
     * <p>In combination with {@link FlowSubscriber}, tracks the changes of an entity.
     * Whenever a concept changes, takes its {@link InvertedTree}
     * before and after the Reasoner applies the changes, and looks for changes in the lineages of the concept.
     * <p>If any change is found, it takes the {@link dev.ikm.komet.kview.controls.InvertedTree.ConceptItem}
     * that changed and expands the {@link KLConceptNavigatorControl} and selects the related concept.
     */
    private class ModifiedEntitySubscriber {

        private final FlowSubscriber<Long> flowSubscriber;
        private final EvtBus eventBus = EvtBusFactory.getDefaultEvtBus();
        private final Subscriber<RefreshCalculatorCacheEvent> refreshEventSubscriber;

        private final SimpleObjectProperty<EntityFacade> modifiedEntityProperty = new SimpleObjectProperty<>() {

            InvertedTree oldInvertedTree;

            @Override
            protected void invalidated() {
                EntityFacade entityFacade = get();
                if (entityFacade != null) {
                    try {
                        InvertedTree newInvertedTree = ConceptNavigatorUtils.buildInvertedTree(entityFacade.nid(), treeView.getNavigator());
                        newInvertedTree.compareTo(oldInvertedTree).ifPresent(item -> {
                            expandConcept(item, ExpandGoal.SELECT);
                            setValue(null);
                        });
                        oldInvertedTree = newInvertedTree;
                    } catch (Exception e) {
                        LOG.warn("Could not build inverted tree for nid {} — ancestor entity may be absent (gRPC mode): {}",
                                entityFacade.nid(), e.getMessage());
                    }
                } else {
                    oldInvertedTree = null;
                }
            }
        };

        ModifiedEntitySubscriber() {
            // refresh Concept Navigator after change in entity ancestors, keeping selection in the concept that changed,
            // if possible
            flowSubscriber = new FlowSubscriber<>(nid -> {
                if (Nid.isNone(nid)) {
                    // Anything may have changed: a load ended, or a server that was away is back.
                    Platform.runLater(treeView::recheckConcepts);
                    return;
                }

                EntityHandle conceptHandle = EntityHandle.get(nid);
                try {
                    if (modifiedEntityProperty.get() == null && conceptHandle.isConcept()) {
                        modifiedEntityProperty.set(conceptHandle.expectConcept());
                    }
                } catch (Exception e) {
                    LOG.error("Error processing modified entity event", e);
                }

                if (modifiedEntityProperty.get() != null && modifiedEntityProperty.get().nid() == nid) {
                    Platform.runLater(() -> modifiedEntityProperty.set(conceptHandle.expectConcept()));
                }
            });

            // Refresh Concept Navigator after import operation, keeping current selection if possible
            refreshEventSubscriber = _ -> {
                ConceptNavigatorTreeItem selectedItem = (ConceptNavigatorTreeItem) treeView.getSelectionModel().getSelectedItem();
                if (selectedItem != null) {
                    Platform.runLater(() ->
                            expandConcept(new InvertedTree.ConceptItem(-1,
                                    selectedItem.getValue().nid(), selectedItem.getValue().description()), ExpandGoal.SELECT));
                } else {
                    ConceptNavigatorUtils.resetConceptNavigator(treeView);
                }
            };

        }

        private boolean subscribed;

        /** Subscribes to cache refreshes while {@code live}, and unsubscribes otherwise. */
        void follow(boolean live) {
            if (live && !subscribed) {
                eventBus.subscribe(CALCULATOR_CACHE_TOPIC, RefreshCalculatorCacheEvent.class, refreshEventSubscriber);
                subscribed = true;
            } else if (!live && subscribed) {
                eventBus.unsubscribe(CALCULATOR_CACHE_TOPIC, RefreshCalculatorCacheEvent.class, refreshEventSubscriber);
                subscribed = false;
            }
        }

        FlowSubscriber<Long> getFlowSubscriber() {
            return flowSubscriber;
        }
    }

    @Override
    public void dispose() {
        liveSubscription.unsubscribe();
        modifiedEntitySubscriber.follow(false);
        super.dispose();
    }
}
