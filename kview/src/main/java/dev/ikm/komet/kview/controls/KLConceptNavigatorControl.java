package dev.ikm.komet.kview.controls;

import dev.ikm.komet.kview.controls.skin.ConceptNavigatorHelper;
import dev.ikm.komet.kview.controls.skin.KLConceptNavigatorTreeViewSkin;
import dev.ikm.komet.navigator.graph.Navigator;
import dev.ikm.tinkar.common.service.TinkExecutor;
import dev.ikm.tinkar.coordinate.navigation.calculator.Edge;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.EntityFacade;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Skin;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.util.Duration;
import org.eclipse.collections.api.list.ImmutableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * <p>The KLConceptNavigatorControl control is a {@link TreeView} that provides a view on to a tree root
 * (of type {@link ConceptNavigatorTreeItem}), allowing traversing down into the children of a TreeItem, recursively
 * until a TreeItem has no children (that is, it is a leaf node in the tree).
 * <p>In the simplest case, ConceptNavigatorTreeItem instances may be created in memory, starting from a rootNid and
 * a {@link Navigator}, as such:
 * <pre><code>
 *
 * private List&lt;ConceptNavigatorTreeItem&gt; getChildren(long nid) {
 *     return getNavigator().getChildEdges(nid).stream()
 *             .map(edge -&gt; getConceptNavigatorTreeItem(edge.destinationNid(), nid))
 *             .toList();
 * }
 *
 * private ConceptNavigatorTreeItem getConceptNavigatorTreeItem(long nid, long parentNid) {
 *     ConceptNavigatorTreeItem conceptNavigatorTreeItem = new ConceptNavigatorTreeItem(getNavigator(), nid, parentNid);
 *     conceptNavigatorTreeItem.getChildren().addAll(getChildren(nid));
 *     return conceptNavigatorTreeItem;
 * }
 *
 * public void createNavigator(long rootNid) {
 *     ConceptNavigatorTreeItem root = getConceptNavigatorTreeItem(EntityHandle.get(rootNid).expectConcept(), -1);
 *     root.setExpanded(true);
 *
 *     KLConceptNavigatorControl conceptNavigator = new KLConceptNavigatorControl();
 *     conceptNavigator.setRoot(root);
 * }
 * </code></pre>
 *
 * <p>This approach works well for simple tree structures, or when the data is not
 * excessive (so that it can easily fit in memory).
 * <p>However, the current implementation takes into account that the tree data can be huge, so
 * the ConceptNavigatorTreeItem instances are created on-demand in a memory-efficient way, only when
 * the user requires them, which is when the treeItem gets expanded:
 * <pre><code>
 *
 * private List&lt;ConceptNavigatorTreeItem&gt; getChildren(long nid) {
 *     return getNavigator().getChildEdges(nid).stream()
 *             .map(edge -&gt; getConceptNavigatorTreeItem(edge.destinationNid(), nid))
 *             .toList();
 * }
 *
 * private ConceptNavigatorTreeItem getConceptNavigatorTreeItem(long nid, long parentNid) {
 *     ConceptNavigatorTreeItem conceptNavigatorTreeItem = new ConceptNavigatorTreeItem(getNavigator(), nid, parentNid);
 *     conceptNavigatorTreeItem.expandedProperty().subscribe((_, expanded) -&gt; {
 *             if (expanded &amp;&amp; conceptNavigatorTreeItem.getChildren().isEmpty()) {
 *                 conceptNavigatorTreeItem.getChildren().addAll(getChildren(nid));
 *             }
 *         });
 *     return conceptNavigatorTreeItem;
 * }
 *
 * public void createNavigator(long rootNid) {
 *     ConceptNavigatorTreeItem root = getConceptNavigatorTreeItem(EntityHandle.get(rootNid).expectConcept(), -1);
 *     root.setExpanded(true);
 *
 *     KLConceptNavigatorControl conceptNavigator = new KLConceptNavigatorControl();
 *     conceptNavigator.setRoot(root);
 * }
 * </code></pre>
 * <p>The visuals of the KLConceptNavigatorControl are customized by replacing the default cell factory with a cell
 * factory is used to generate {@link KLConceptNavigatorTreeCell} instances, which are used to represent an item
 * in the TreeView.
 * <p>This TreeView implementation is customized with connecting lines are added between a
 * {@link ConceptNavigatorTreeItem} and all its ancestors, to illustrate the concept lineage. These lines become
 * highlighted when the concepts are long-hovered or selected.
 * <p>A floating or sticky header is added, on top of the cells.</p>
 */
public class KLConceptNavigatorControl extends TreeView<ConceptFacade> {

    private static final Logger LOG = LoggerFactory.getLogger(KLConceptNavigatorControl.class);

    /**
     * <p>Sets the maximum level of indentation expected in the dataset. This is required to create in advance
     * the pseudoClasses for all the connecting lines that are drawn per {@link KLConceptNavigatorTreeCell} based
     * on the indentation level of a given {@link ConceptNavigatorTreeItem}.
     * <p>If needed, it can be increased without any significant performance lost.</p>
     * @see ConceptNavigatorUtils#STYLE
     */
    public static final int MAX_LEVEL = 32;

    /**
     * How long the children of a concept may take to arrive before its row says that they are loading. Most
     * rows open faster than this, and a loading indicator on each of them would only flicker.
     */
    private static final Duration LOADING_DELAY = Duration.millis(300);

    /** How many of a concept's children are waited for before they show: about as many as fit a tall window. */
    private static final int ROWS_AWAITED = 50;

    /**
     * Used to access internal methods of KLConceptNavigatorControl from
     * {@link dev.ikm.komet.kview.controls.skin.KLConceptNavigatorTreeViewSkin}.
     */
    static {
        ConceptNavigatorHelper.setConceptNavigatorAccessor(new ConceptNavigatorHelper.ConceptNavigatorAccessor() {

            @Override
            public Future<Boolean> fetchChildrenTask(KLConceptNavigatorControl treeView, ConceptNavigatorTreeItem item) {
                return treeView.fetchChildrenTask(item);
            }

            @Override
            public ConceptNavigatorTreeItem getConceptNavigatorTreeItem(KLConceptNavigatorControl treeView, long nid, long parentNid) {
                return treeView.getConceptNavigatorTreeItem(nid, parentNid);
            }
        });
    }

    private KLConceptNavigatorTreeViewSkin conceptNavigatorTreeViewSkin;

    /**
     * <p>Creates a {@link KLConceptNavigatorControl} instance, and sets by default a hidden root tree item, and a
     * multiple selection mode.
     * <p>{@link KLConceptNavigatorTreeCell} is set as the cell factory.
     * <p>Listeners are added to keep the highlighted {@link ConceptNavigatorTreeItem} in sync with
     * the current selected item.
     * @see KLConceptNavigatorTreeViewSkin#selectAllAncestors(ConceptNavigatorTreeItem)
     */
    public KLConceptNavigatorControl() {
        setShowRoot(false);
        getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);

        setCellFactory(p -> new KLConceptNavigatorTreeCell(this));
        expandedItemCountProperty().subscribe((o, n) -> {
            if (conceptNavigatorTreeViewSkin == null) {
                return;
            }
            // clean up
            conceptNavigatorTreeViewSkin.unhoverAllItems();
            conceptNavigatorTreeViewSkin.unselectAllItems();
            ConceptNavigatorTreeItem selectedItem = (ConceptNavigatorTreeItem) getSelectionModel().getSelectedItem();
            if (selectedItem != null && isFocusInside()) {
                conceptNavigatorTreeViewSkin.selectAllAncestors(selectedItem);
            }
            conceptNavigatorTreeViewSkin.refreshActiveTrail();
        });
        activeComponent.subscribe(_ -> {
            if (conceptNavigatorTreeViewSkin != null) {
                conceptNavigatorTreeViewSkin.refreshActiveTrail();
            }
            if (isFollowActiveComponent()) {
                showActiveComponent();
            }
        });
        followActiveComponent.subscribe(follow -> {
            if (follow) {
                showActiveComponent();
            }
        });
        getSelectionModel().selectedItemProperty().subscribe((o, n) -> {
            if (conceptNavigatorTreeViewSkin == null) {
                return;
            }
            conceptNavigatorTreeViewSkin.unhoverAllItems();
            if (o != null) {
                conceptNavigatorTreeViewSkin.unselectAllItems();
            }
            if (n != null && isFocusInside()) {
                conceptNavigatorTreeViewSkin.selectAllAncestors((ConceptNavigatorTreeItem) n);
            }
        });
        // The selected row and its trail show only while the navigator has focus. Without it the user is
        // working elsewhere, and what stays is the active component's trail and the long hover, which
        // depends on the pointer alone.
        sceneProperty().flatMap(Scene::focusOwnerProperty).subscribe(focusOwner -> {
            Node node = focusOwner;
            while (node != null && node != this) {
                node = node.getParent();
            }
            focusInside.set(node == this);
        });
        focusInside.subscribe(focused -> {
            if (conceptNavigatorTreeViewSkin == null) {
                return;
            }
            conceptNavigatorTreeViewSkin.unhoverAllItems();
            conceptNavigatorTreeViewSkin.unselectAllItems();
            ConceptNavigatorTreeItem selectedItem = (ConceptNavigatorTreeItem) getSelectionModel().getSelectedItem();
            if (focused && selectedItem != null) {
                conceptNavigatorTreeViewSkin.selectAllAncestors(selectedItem);
            }
        });

        getStyleClass().add("concept-navigator-control");
        getStylesheets().add(getUserAgentStylesheet());
        getStylesheets().add(ConceptNavigatorUtils.STYLE);
    }

    /**
     * <p>String property that is used to define the text for the floating or sticky header.
     * <p>If null or not set, the header is not visible</p>
     */
    private final StringProperty headerProperty = new SimpleStringProperty(this, "header");
    public final StringProperty headerProperty() {
       return headerProperty;
    }
    public final String getHeader() {
       return headerProperty.get();
    }
    public final void setHeader(String value) {
        headerProperty.set(value);
    }

    /**
     * <p>This property sets a {@link Function} that can be used to define an {@link Consumer<ConceptFacade>} after
     * a given {@link CONTEXT_MENU_ACTION action}, so when one or more {@link ConceptFacade} items are
     * selected from the {@link KLConceptNavigatorControl}, the operation defined for such function can be performed for
     * each of them.
     * <p>For instance, after selecting a number of items, a drag and drop gesture would drag those items from
     * the control and drop them in the {@link KLWorkspace}.
     */
    private final ObjectProperty<Function<CONTEXT_MENU_ACTION, Consumer<ConceptFacade>>> onActionProperty = new SimpleObjectProperty<>(this, "onAction");
    public final ObjectProperty<Function<CONTEXT_MENU_ACTION, Consumer<ConceptFacade>>> onActionProperty() {
       return onActionProperty;
    }
    public final Function<CONTEXT_MENU_ACTION, Consumer<ConceptFacade>> getOnAction() {
       return onActionProperty.get();
    }
    public final void setOnAction(Function<CONTEXT_MENU_ACTION, Consumer<ConceptFacade>> value) {
        onActionProperty.set(value);
    }

    /**
     * Action to perform when the user clicks on a context menu option that corresponds to Window created
     * in the KL Editor.
     * The BiConsumer receives the Concept that the user right-clicked on and the Window title.
     */
    private final ObjectProperty<BiConsumer<ConceptFacade, String>> onKLAction = new SimpleObjectProperty<>();
    public BiConsumer<ConceptFacade, String> getOnKLAction() { return onKLAction.get(); }
    public ObjectProperty<BiConsumer<ConceptFacade, String>> onKLActionProperty() { return onKLAction; }
    public void setOnKLAction(BiConsumer<ConceptFacade, String> consumer) { onKLAction.set(consumer); }

    /**
     * Action to perform when the user clicks on a context menu option that opens an editor-designed
     * layout as a {@code DynamicCard} (the kview-free, layout-engine card).
     * The BiConsumer receives the Concept that the user right-clicked on and the layout title.
     */
    private final ObjectProperty<BiConsumer<ConceptFacade, String>> onKLDynamicCardAction = new SimpleObjectProperty<>();
    public BiConsumer<ConceptFacade, String> getOnKLDynamicCardAction() { return onKLDynamicCardAction.get(); }
    public ObjectProperty<BiConsumer<ConceptFacade, String>> onKLDynamicCardActionProperty() { return onKLDynamicCardAction; }
    public void setOnKLDynamicCardAction(BiConsumer<ConceptFacade, String> consumer) { onKLDynamicCardAction.set(consumer); }

    /**
     * Action to perform when the user double-clicks a concept in the navigator, to open it
     * in the KL-driven general-purpose concept window. The Consumer receives the concept that was
     * double-clicked. An alt + double-click goes through
     * {@link #onClassicConceptWindowActionProperty()} instead.
     */
    private final ObjectProperty<Consumer<ConceptFacade>> onKLConceptWindowAction = new SimpleObjectProperty<>();
    public Consumer<ConceptFacade> getOnKLConceptWindowAction() { return onKLConceptWindowAction.get(); }
    public ObjectProperty<Consumer<ConceptFacade>> onKLConceptWindowActionProperty() { return onKLConceptWindowAction; }
    public void setOnKLConceptWindowAction(Consumer<ConceptFacade> consumer) { onKLConceptWindowAction.set(consumer); }

    /**
     * Action to perform when the user alt + double-clicks a concept in the navigator, to open it
     * in the classic concept window. The Consumer receives the concept that was double-clicked.
     */
    private final ObjectProperty<Consumer<ConceptFacade>> onClassicConceptWindowAction = new SimpleObjectProperty<>();
    public Consumer<ConceptFacade> getOnClassicConceptWindowAction() { return onClassicConceptWindowAction.get(); }
    public ObjectProperty<Consumer<ConceptFacade>> onClassicConceptWindowActionProperty() { return onClassicConceptWindowAction; }
    public void setOnClassicConceptWindowAction(Consumer<ConceptFacade> consumer) { onClassicConceptWindowAction.set(consumer); }

    /**
     * Action to perform when a concept cannot be displayed in this navigator, for example when a retired
     * (inactive) concept is dragged into a navigator that shows only active concepts. The BiConsumer receives
     * the {@link ConceptFacade} that could not be shown (which may be {@code null} if the concept does not exist)
     * and an informative message explaining why, including an investigation of the concept's state.
     * <p>If no handler is set, the failure is reported to the log only.
     * @see dev.ikm.komet.kview.controls.ConceptNavigatorUtils#investigateUndisplayableConcept(int, dev.ikm.komet.navigator.graph.Navigator)
     */
    private final ObjectProperty<BiConsumer<ConceptFacade, String>> onConceptNavigationFailed = new SimpleObjectProperty<>(this, "onConceptNavigationFailed");
    public BiConsumer<ConceptFacade, String> getOnConceptNavigationFailed() { return onConceptNavigationFailed.get(); }
    public ObjectProperty<BiConsumer<ConceptFacade, String>> onConceptNavigationFailedProperty() { return onConceptNavigationFailed; }
    public void setOnConceptNavigationFailed(BiConsumer<ConceptFacade, String> consumer) { onConceptNavigationFailed.set(consumer); }

    /**
     * <p>Double property that sets the milliseconds of activation or delay for highlighting a
     * {@link ConceptNavigatorTreeItem} and its ancestors, or for showing a tooltip, after "long" hovering over
     * such item.</p>
     * <p>The 'long-hover` event is defined as the sustained hovering over an item that lasts at least the
     * activation milliseconds.</p>
     * <p>The default value is set to 500 ms.</p>
     */
    private final DoubleProperty activationProperty = new SimpleDoubleProperty(this, "activation", 500);
    public final DoubleProperty activationProperty() {
       return activationProperty;
    }
    public final double getActivation() {
       return activationProperty.get();
    }
    public final void setActivation(double value) {
        activationProperty.set(value);
    }

    /**
     * <p>Object property that sets the {@link Navigator} that holds the dataset used to construct this
     * {@link KLConceptNavigatorControl}.</p>
     * <p>Only after a valid Navigator is set, the first {@link ConceptNavigatorTreeItem} is created
     * and set as root the treeView.</p>
     * <p>The root is hidden, so all its direct children are initially visible and collapsed. Only when
     * the user expands any of those items, the related children are created and added to the treeView,
     * and so on and so forth.
     */
    private final ObjectProperty<Navigator> navigatorProperty = new SimpleObjectProperty<>(this, "navigator") {
        @Override
        protected void invalidated() {
            if (get() != null) {
                List<ConceptNavigatorTreeItem> roots = getConceptNavigatorRoot();
                if (roots.isEmpty()) {
                    return;
                }
                ConceptNavigatorTreeItem first = roots.getFirst();
                setRoot(first);
                // debug
//                new Thread(() -> ConceptNavigatorUtils.getConceptNavigatorDepth(first.getValue().nid(), get())).start();
            }
        }
    };
    public final ObjectProperty<Navigator> navigatorProperty() {
       return navigatorProperty;
    }
    public final Navigator getNavigator() {
       return navigatorProperty.get();
    }
    public final void setNavigator(Navigator value) {
        navigatorProperty.set(value);
    }

    /**
     * <p>Boolean property that toggles the visibility of the tags that are applied to some concepts.
     */
    private final BooleanProperty showTagsProperty = new SimpleBooleanProperty(this, "showTags");
    public final BooleanProperty showTagsProperty() {
       return showTagsProperty;
    }
    public final boolean isShowTags() {
       return showTagsProperty.get();
    }
    public final void setShowTags(boolean value) {
        showTagsProperty.set(value);
    }

    /**
     * <p>Boolean property that toggles the defined mark — the dot a sufficiently defined concept
     * carries — on every concept tile (and its tooltip). On by default; the host follows the
     * app-wide glyph settings (ikmdev/komet-desktop#153).
     * @see ConceptNavigatorTreeItem#definedProperty()
     */
    private final BooleanProperty showDefinitionStatusProperty = new SimpleBooleanProperty(this, "showDefinitionStatus", true);
    public final BooleanProperty showDefinitionStatusProperty() {
       return showDefinitionStatusProperty;
    }
    public final boolean isShowDefinitionStatus() {
       return showDefinitionStatusProperty.get();
    }
    public final void setShowDefinitionStatus(boolean value) {
        showDefinitionStatusProperty.set(value);
    }

    /**
     * <p>Boolean property that toggles the multiple-parents mark — the tree a concept with more
     * than one parent carries, which opens its {@link LineageBox} — on every concept tile. On by
     * default; the host follows the app-wide glyph settings (ikmdev/komet-desktop#153).
     * @see ConceptNavigatorTreeItem#multiParentProperty()
     */
    private final BooleanProperty showMultipleParentsProperty = new SimpleBooleanProperty(this, "showMultipleParents", true);
    public final BooleanProperty showMultipleParentsProperty() {
       return showMultipleParentsProperty;
    }
    public final boolean isShowMultipleParents() {
       return showMultipleParentsProperty.get();
    }
    public final void setShowMultipleParents(boolean value) {
        showMultipleParentsProperty.set(value);
    }

    // -- active component
    /**
     * The component the user is working on outside the navigator, such as the one framed by the
     * journal's focused window. Its row shows its identicon in full colour, like the hovered and
     * selected rows, while every other row's identicon stays muted. Null when there is none.
     */
    private final ObjectProperty<EntityFacade> activeComponent = new SimpleObjectProperty<>(this, "activeComponent");
    public final ObjectProperty<EntityFacade> activeComponentProperty() { return activeComponent; }
    public final EntityFacade getActiveComponent() { return activeComponent.get(); }
    public final void setActiveComponent(EntityFacade value) { activeComponent.set(value); }

    // -- show identicons
    /**
     * Whether every concept tile leads with its concept's identicon. On by default; the host follows
     * the app-wide setting for the identicons of the journal's left side panel. While off, the row
     * of the active component keeps its other marks: its colour and the trail of its ancestors.
     */
    private final BooleanProperty showIdenticons = new SimpleBooleanProperty(this, "showIdenticons", true);
    public final BooleanProperty showIdenticonsProperty() { return showIdenticons; }
    public final boolean isShowIdenticons() { return showIdenticons.get(); }
    public final void setShowIdenticons(boolean value) { showIdenticons.set(value); }

    // -- follow active component
    /**
     * Whether the treeView brings the row of the {@link #activeComponentProperty() active component}
     * into view each time that component changes, and when this is switched on. Off by default.
     * @see #showActiveComponent()
     */
    private final BooleanProperty followActiveComponent = new SimpleBooleanProperty(this, "followActiveComponent");
    public final BooleanProperty followActiveComponentProperty() { return followActiveComponent; }
    public final boolean isFollowActiveComponent() { return followActiveComponent.get(); }
    public final void setFollowActiveComponent(boolean value) { followActiveComponent.set(value); }

    // -- focus inside
    /**
     * Whether the scene's focus owner is the navigator or a node inside it. The selected row and its
     * trail are drawn only while it is. {@code focusWithin} does not say this for a tree: the cell of
     * the focus model's row counts as focused whether or not the tree holds the keyboard focus.
     */
    private final ReadOnlyBooleanWrapper focusInside = new ReadOnlyBooleanWrapper(this, "focusInside");
    public final ReadOnlyBooleanProperty focusInsideProperty() { return focusInside.getReadOnlyProperty(); }
    public final boolean isFocusInside() { return focusInside.get(); }

    /**
     * <p>This enum defines the possible actions that can be executed from the
     * different context menus that are shown for this control.
     * @see #onActionProperty()
     * @see SingleSelectionContextMenu
     * @see MultipleSelectionContextMenu
     */
    public enum CONTEXT_MENU_ACTION {
        /**
         * <p>For a single ConceptNavigatorTreeItem, when this action is fired, show a submenu with a menuItem
         * per related concept, with its own action.
         * @see ConceptNavigatorTreeItem#relatedConceptsProperty()
         */
        SHOW_RELATED_CONCEPTS,

        /**
         * <p>For a single ConceptNavigatorTreeItem, when this action is fired, open it in the
         * workspace.
         * @see KLWorkspace
         */
        OPEN_IN_WORKSPACE,

        /**
         * <p>For a multiple selection of ConceptNavigatorTreeItem, when this action is fired, open them in the
         * workspace.</p>
         * @see KLWorkspace
         */
        POPULATE_SELECTION,

        /**
         * TODO
         */
        SEND_TO_JOURNAL,

        /**
         * TODO
         */
        SEND_TO_CHAPTER,

        /**
         * TODO
         */
        COPY,

        /**
         * TODO
         */
        SAVE_TO_FAVORITES;

        public static List<CONTEXT_MENU_ACTION> getSingleActions() {
            return List.of(SHOW_RELATED_CONCEPTS, OPEN_IN_WORKSPACE);
        }

        public static List<CONTEXT_MENU_ACTION> getMultipleActions() {
            return List.of(POPULATE_SELECTION, SEND_TO_JOURNAL, SEND_TO_CHAPTER, COPY, SAVE_TO_FAVORITES);
        }


    }

    /** {@inheritDoc} **/
    @Override
    protected Skin<?> createDefaultSkin() {
        conceptNavigatorTreeViewSkin = new KLConceptNavigatorTreeViewSkin(this);
        return conceptNavigatorTreeViewSkin;
    }

    /** {@inheritDoc} **/
    @Override
    public String getUserAgentStylesheet() {
        return KLConceptNavigatorControl.class.getResource("concept-navigator.css").toExternalForm();
    }

    /**
     * <p>Once the {@link Navigator} is set, gets the root nids, and for each of those creates a
     * {@link ConceptNavigatorTreeItem}</p>
     * <p>While {@link Navigator#getRootNids()} returns an array, only the first item will be actually
     * set as root of this {@link KLConceptNavigatorControl}.
     * @return a list of {@link ConceptNavigatorTreeItem}
     */
    private List<ConceptNavigatorTreeItem> getConceptNavigatorRoot() {
        return Arrays.stream(getNavigator().getRootNids())
                .mapToObj(rootNid -> getConceptNavigatorTreeItem(rootNid, -1))
                .filter(treeItem -> treeItem != null)
                .peek(treeItem -> {
                    fetchChildren(treeItem);
                    treeItem.setExpanded(true);
                })
                .toList();
    }

    /**
     * For a given nid of a parent concept, {@link Navigator#getChildNids(int)} provides a list of
     * {@link dev.ikm.tinkar.coordinate.navigation.calculator.Edge}, that is used to generate a
     * list of {@link ConceptNavigatorTreeItem} as children of that concept.
     * @param nid the nid of a parent concept
     * @return a list of {@link ConceptNavigatorTreeItem} with the children of that parent
     */
    private List<ConceptNavigatorTreeItem> getChildren(long nid) {
        return getChildren(nid, getNavigator().getChildEdges(nid));
    }

    /**
     * Generates the children of a concept from its child edges, for a caller that has read them already:
     * reading them sorts them by name, a slow step for a concept with tens of thousands of children.
     * <p>Each child takes several reads of the store (the concept, its description, whether it is defined,
     * its parents), so the children are built on several threads: one after another, the 40,000 children
     * of a concept take several seconds. The list keeps the order of the edges.
     * @param nid the nid of a parent concept
     * @param edges the child edges of that concept
     * @return a list of {@link ConceptNavigatorTreeItem} with the children of that parent, in the order of the edges
     */
    private List<ConceptNavigatorTreeItem> getChildren(long nid, ImmutableList<Edge> edges) {
        return edges.parallelStream()
                .map(edge -> getConceptNavigatorTreeItem(edge.destinationNid(), nid))
                .filter(item -> item != null)
                .toList();
    }

    /**
     * <p>Create a {@link ConceptNavigatorTreeItem} without descendents.
     * <p> Only if this item is not a leaf and the user expands it, its children are
     * really generated, in a background thread.
     * @param nid the nid of the concept
     * @param parentNid the nid of the parent of the concept, or -1 if root.
     * @return a {@link ConceptNavigatorTreeItem} for that concept
     */
    private ConceptNavigatorTreeItem getConceptNavigatorTreeItem(long nid, long parentNid) {
        ConceptNavigatorTreeItem conceptNavigatorTreeItem = createSingleConceptNavigatorTreeItem(nid, parentNid);
        if (conceptNavigatorTreeItem == null) {
            return null;
        }
        conceptNavigatorTreeItem.expandedProperty().subscribe((_, expanded) -> {
            if (expanded && conceptNavigatorTreeItem.getChildren().isEmpty()) {
                // when a new branch is expanded, prune the collapsed branches of the treeView,
                // to keep as much low number of items in the treeView as possible
                if (getRoot() != null) {
                    ConceptNavigatorUtils.iterateTree((ConceptNavigatorTreeItem) getRoot(), i -> {
                        if (i != null && i.getValue().nid() != nid && !i.getChildren().isEmpty() && !i.isExpanded()) {
                            i.getChildren().clear();
                        }
                    });
                }
                TinkExecutor.threadPool().execute(() -> {
                    Future<Boolean> booleanFuture = fetchChildrenTask(conceptNavigatorTreeItem);
                    if (booleanFuture != null) {
                        try {
                            if (!booleanFuture.get()) {
                                // There was an error, the list of children was null or empty
                            }
                        } catch (InterruptedException | ExecutionException e) {
                            // log error
                            throw new RuntimeException(e);
                        }
                    }
                });
            }
        });
        return conceptNavigatorTreeItem;
    }

    /**
     * <p>Gets the children of a given {@link ConceptNavigatorTreeItem} that doesn't have its descendents
     * generated yet, in the JavaFX Application Thread.
     * @param conceptNavigatorTreeItem the {@link ConceptNavigatorTreeItem} that doesn't have its children added yet.
     */
    private void fetchChildren(ConceptNavigatorTreeItem conceptNavigatorTreeItem) {
        long nid = conceptNavigatorTreeItem.getValue().nid();
        if (!getNavigator().getChildEdges(nid).isEmpty()) {
            conceptNavigatorTreeItem.getChildren().addAll(getChildren(nid));
        }
    }

    /**
     * <p>A task that generates the children of a given {@link ConceptNavigatorTreeItem}, in a background thread,
     * and returns true if a non-empty children list is found.
     * <p>If the children take longer than {@link #LOADING_DELAY} to arrive, the item is told that it is loading
     * ({@link ConceptNavigatorTreeItem#loadingProperty()}), so its row shows it until they are added. The wait
     * starts before the children are read, a slow step for a concept with tens of thousands of them; how many
     * are coming ({@link ConceptNavigatorTreeItem#loadingChildCountProperty()}) follows once they are read.
     * @param conceptNavigatorTreeItem the {@link ConceptNavigatorTreeItem} that doesn't have its children added yet.
     * @return a future with a boolean result that is true if the {@link ConceptNavigatorTreeItem} has its children
     * added, false if the list is null or empty, or null if the item doesn't have any children to fetch
     * in the first place.
     */
    private Future<Boolean> fetchChildrenTask(ConceptNavigatorTreeItem conceptNavigatorTreeItem) {
        long nid = conceptNavigatorTreeItem.getValue().nid();
        PauseTransition loadingDelay = new PauseTransition(LOADING_DELAY);
        loadingDelay.setOnFinished(_ -> conceptNavigatorTreeItem.setLoading(true));
        Platform.runLater(loadingDelay::play);
        // Asked without reading the children, which would sort them by name.
        if (getNavigator().isLeaf(nid)) {
            Platform.runLater(() -> {
                loadingDelay.stop();
                conceptNavigatorTreeItem.setLoading(false);
            });
            return null;
        }
        return TinkExecutor.threadPool().submit(() -> {
            ImmutableList<Edge> edges = getNavigator().getChildEdges(nid);
            Platform.runLater(() -> conceptNavigatorTreeItem.setLoadingChildCount(edges.size()));
            List<ConceptNavigatorTreeItem> children = getChildren(nid, edges);
            // Still loading, to the user, until the rows they will see first can be drawn whole.
            children.stream().limit(ROWS_AWAITED).forEach(ConceptNavigatorTreeItem::awaitLeaf);
            CountDownLatch latch = new CountDownLatch(1);
            Platform.runLater(() -> {
                loadingDelay.stop();
                conceptNavigatorTreeItem.setLoading(false);
                conceptNavigatorTreeItem.setLoadingChildCount(0);
                // A recheck may have added them meanwhile.
                Set<Long> present = childNids(conceptNavigatorTreeItem);
                ConceptNavigatorUtils.addChildren(conceptNavigatorTreeItem, present.isEmpty() ? children
                        : children.stream().filter(child -> !present.contains(child.getValue().nid())).toList());
                latch.countDown();
            });
            latch.await();
            return children != null && !children.isEmpty();
        });
    }

    /** A concept in the tree when a recheck began, and its children if it is to have any there. */
    private record InTree(ConceptNavigatorTreeItem item, long nid, boolean leaf, Set<Long> childNids) {}

    /**
     * <p>Asks the {@link Navigator} again about every concept in the tree, for when what it said may have been
     * incomplete: over a connection to a server, a concept whose children could not be read is shown as having
     * none.
     * <p>Only adds what was missing: the arrow of a concept that has children after all, the children an open
     * concept lacks, the marks, the names. Nothing is closed or removed, so the user keeps their place.
     * <p>Called in the JavaFX Application Thread; the reads are made in the background.
     */
    public void recheckConcepts() {
        if (!(getRoot() instanceof ConceptNavigatorTreeItem root) || root.getValue() == null || getNavigator() == null) {
            return;
        }
        List<InTree> concepts = new ArrayList<>();
        Consumer<ConceptNavigatorTreeItem> collect = item -> {
            boolean showsChildren = !item.getChildren().isEmpty() || (item.isExpanded() && !item.isLeaf());
            concepts.add(new InTree(item, item.getValue().nid(), item.isLeaf(),
                    showsChildren ? childNids(item) : null));
        };
        collect.accept(root);
        ConceptNavigatorUtils.iterateTree(root, collect);
        Navigator navigator = getNavigator();
        TinkExecutor.threadPool().execute(() -> {
            for (InTree concept : concepts) {
                try {
                    recheck(navigator, concept);
                } catch (RuntimeException e) {
                    LOG.warn("Could not check {} again: {}", concept.item().getValue(), e.toString());
                }
            }
            Platform.runLater(() -> concepts.forEach(concept -> concept.item().rechecked()));
        });
    }

    private void recheck(Navigator navigator, InTree concept) {
        ConceptNavigatorTreeItem item = concept.item();
        boolean foundChildren = concept.leaf() && !ConceptNavigatorUtils.isLeaf(navigator, concept.nid());
        boolean defined = ConceptNavigatorUtils.isDefined(navigator.getViewCalculator(), item.getValue());
        boolean multiParent = ConceptNavigatorUtils.getParentNids(navigator, concept.nid()).length > 1;
        List<Long> order;
        List<ConceptNavigatorTreeItem> missing;
        if (concept.childNids() == null) {
            order = List.of();
            missing = List.of();
        } else {
            order = navigator.getChildEdges(concept.nid()).collect(Edge::destinationNid).toList();
            missing = order.stream()
                    .filter(nid -> !concept.childNids().contains(nid))
                    .map(nid -> getConceptNavigatorTreeItem(nid, concept.nid()))
                    .filter(Objects::nonNull)
                    .toList();
        }
        if (!foundChildren && missing.isEmpty() && defined == item.isDefined() && multiParent == item.isMultiParent()) {
            return;
        }
        Platform.runLater(() -> {
            if (foundChildren) {
                // An item opened while it was taken for a leaf would not ask for its children when opened again.
                item.setExpanded(false);
                item.foundChildren();
            }
            if (defined) {
                item.setDefined(true);
            }
            if (multiParent) {
                item.setMultiParent(true);
            }
            addMissingChildren(item, order, missing);
        });
    }

    private static Set<Long> childNids(TreeItem<ConceptFacade> item) {
        return item.getChildren().stream().map(child -> child.getValue().nid()).collect(Collectors.toSet());
    }

    /** Puts the missing children among those the item has, in the given order, and keeps the selection. */
    private void addMissingChildren(ConceptNavigatorTreeItem item, List<Long> order, List<ConceptNavigatorTreeItem> missing) {
        Map<Long, TreeItem<ConceptFacade>> children = new LinkedHashMap<>();
        item.getChildren().forEach(child -> children.put(child.getValue().nid(), child));
        int before = children.size();
        // The item may have got some of them since the recheck began.
        missing.forEach(child -> children.putIfAbsent(child.getValue().nid(), child));
        if (children.size() == before) {
            return;
        }
        List<TreeItem<ConceptFacade>> ordered = new ArrayList<>();
        for (long nid : order) {
            TreeItem<ConceptFacade> child = children.remove(nid);
            if (child != null) {
                ordered.add(child);
            }
        }
        ordered.addAll(children.values());

        TreeItem<ConceptFacade> selected = getSelectionModel().getSelectedItem();
        boolean expanded = item.isExpanded();
        item.getChildren().clear();
        ConceptNavigatorUtils.addChildren(item, ordered);
        item.setExpanded(expanded);
        if (selected != null && getSelectionModel().getSelectedItem() != selected) {
            getSelectionModel().clearSelection();
            getSelectionModel().select(selected);
        }
    }

    /**
     * <p>Creates a {@link ConceptNavigatorTreeItem} without children, based on a given nid of the related
     * {@link ConceptFacade}, and the parent nid of the parent concept (or -1 if root).
     * <p>Sets its {@link ConceptNavigatorTreeItem#definedProperty()},
     * {@link ConceptNavigatorTreeItem#multiParentProperty()} and {@link ConceptNavigatorTreeItem#tagProperty()},
     * but it doesn't fetch any children.
     * @param nid the nid of the concept
     * @param parentNid the nid of the parent of the concept, or -1 if root.
     * @return a {@link ConceptNavigatorTreeItem} for that concept, without children.
     */
    private ConceptNavigatorTreeItem createSingleConceptNavigatorTreeItem(long nid, long parentNid) {
        ConceptFacade facade = EntityHandle.get(nid).asConcept().orElse(null);
        if (facade == null) {
            return null;
        }
        ConceptNavigatorTreeItem conceptNavigatorTreeItem = new ConceptNavigatorTreeItem(getNavigator(), facade, parentNid);
        conceptNavigatorTreeItem.setDefined(ConceptNavigatorUtils.isDefined(getNavigator().getViewCalculator(), facade));
        conceptNavigatorTreeItem.setMultiParent(ConceptNavigatorUtils.getParentNids(getNavigator(), nid).length > 1);
        // DUMMY!
        int nextTag = new Random().nextInt(100);
        conceptNavigatorTreeItem.setTag(ConceptNavigatorTreeItem.TAG.values()[nextTag < 90 ? 0 : nextTag < 95 ? 1 : 2]);
        return conceptNavigatorTreeItem;
    }

    /**
     * <p>Expands the treeView starting from its root node, so this concept gets visible, and
     * then highlights it.
     * <p>From all the possible concept's lineages, the one that gets expanded is the shorter one
     * that matches both its nid and parent nid.
     * @param conceptItem a {@link dev.ikm.komet.kview.controls.InvertedTree.ConceptItem}
     * @see ConceptNavigatorUtils#findShorterLineage(InvertedTree.ConceptItem, Navigator)
     */
    public void expandAndHighlightConcept(InvertedTree.ConceptItem conceptItem) {
        conceptNavigatorTreeViewSkin.expandAndHighlightConcept(conceptItem);
    }

    /**
     * <p>Toggles off the highlight state of every concept that might have it in this treeView.
     */
    public void unhighlightConceptsWithDelay() {
        PauseTransition pause = new PauseTransition(Duration.millis(getActivation()));
        pause.setOnFinished(_ -> ConceptNavigatorUtils.iterateTree((ConceptNavigatorTreeItem) getRoot(), item -> item.setHighlighted(false)));
        pause.play();
    }

    /**
     * <p>Expands the treeView starting from its root node, so this concept gets visible, and
     * then selects it.
     * <p>From all the possible concept's lineages, the one that gets expanded is the shorter one
     * that matches both its nid and parent nid.
     * @param conceptItem a {@link dev.ikm.komet.kview.controls.InvertedTree.ConceptItem}
     * @see ConceptNavigatorUtils#findShorterLineage(InvertedTree.ConceptItem, Navigator)
     */
    public void expandAndSelectConcept(InvertedTree.ConceptItem conceptItem) {
        conceptNavigatorTreeViewSkin.expandAndSelectConcept(conceptItem);
    }

    /**
     * <p>Brings the row of the {@link #activeComponentProperty() active component} into view: expands
     * the treeView down to it if it has to, and scrolls to it if it is off screen. The selection and
     * the rest of the treeView stay as they are.
     * <p>Does nothing while the active component is not a concept.
     * @see #followActiveComponentProperty()
     */
    public void showActiveComponent() {
        if (getActiveComponent() instanceof ConceptFacade concept && conceptNavigatorTreeViewSkin != null) {
            conceptNavigatorTreeViewSkin.revealConcept(concept.nid());
        }
    }

}
