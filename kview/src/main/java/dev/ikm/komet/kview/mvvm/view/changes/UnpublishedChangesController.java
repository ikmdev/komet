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
package dev.ikm.komet.kview.mvvm.view.changes;

import dev.ikm.komet.framework.controls.KonceptBadge;
import dev.ikm.komet.framework.settings.KonceptGlyphSettings;
import dev.ikm.komet.framework.observable.read.NavigationReads;
import dev.ikm.komet.framework.view.ObservableEditCoordinate;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.controls.CommitCheck;
import dev.ikm.komet.kview.controls.ServiceMessages;
import dev.ikm.komet.kview.controls.UnsentChanges;
import dev.ikm.komet.kview.events.MakeConceptWindowEvent;
import dev.ikm.komet.kview.events.MakeKLWindowEvent;
import dev.ikm.komet.kview.events.genediting.MakeGenEditingWindowEvent;
import dev.ikm.komet.kview.klwindows.ChapterKlWindow;
import dev.ikm.komet.kview.mvvm.model.ViewCoordinateHelper;
import dev.ikm.komet.layout.editor.StandardEditorWindows;
import dev.ikm.komet.terms.KometConcept;
import dev.ikm.tinkar.common.alert.AlertObject;
import dev.ikm.tinkar.common.alert.AlertStreams;
import dev.ikm.tinkar.common.flow.FlowSubscriber;
import dev.ikm.tinkar.common.service.TinkExecutor;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.ConceptEntity;
import dev.ikm.tinkar.entity.ConceptVersionRecord;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.EntityVersion;
import dev.ikm.tinkar.entity.PatternVersionRecord;
import dev.ikm.tinkar.entity.SemanticVersionRecord;
import dev.ikm.tinkar.entity.StampEntity;
import dev.ikm.tinkar.entity.boundary.Reach;
import dev.ikm.tinkar.entity.transaction.CancelTransactionTask;
import dev.ikm.tinkar.entity.transaction.CancelVersionTask;
import dev.ikm.tinkar.entity.transaction.CommitTransactionTask;
import dev.ikm.tinkar.entity.transaction.CommitVersionTask;
import dev.ikm.tinkar.entity.transaction.Transaction;
import dev.ikm.tinkar.events.CommitEvent;
import dev.ikm.tinkar.events.EvtBus;
import dev.ikm.tinkar.events.EvtBusFactory;
import dev.ikm.tinkar.events.FrameworkTopics;
import dev.ikm.tinkar.events.Subscriber;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.KernelPattern;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.stream.Collectors;

/**
 * The journal sidebar's unpublished-changes tray: every component with a version saved in an
 * open {@link Transaction}, in sections by reach ({@link UnpublishedSection}): ubiquitous, shared
 * and local, each saying who gets its changes once they are published. Under a section are the
 * modules its changes are written in ({@link UnpublishedModule}), which is where each is published
 * ({@link PublishStamps}); for shared and local changes a module is a document's own. Under a
 * module the changes are grouped under the component each is on (a concept or a pattern), and
 * nested under the listed change it is on in turn (a dialect under its description). The footer
 * has the path to publish on, and publishes (commits) or discards (cancels) everything listed.
 * Every component's row leads with its {@link KonceptBadge}: its identicon tells two components
 * of the same name apart. The menu of a section, a module, a group or a row publishes or discards
 * just that, and a group's or a row's opens the component in its window; a double-click on a
 * component's row opens the review window ({@link ChangeReviewKlWindow}) on it, which steps
 * through the components in the tray's order.
 * <p>
 * Changes that were published but did not reach the IKE Service ({@link UnsentChanges}) are listed
 * too, and say so, until it has them. To publish one is to send it again. It is committed, so a
 * discard leaves it.
 * <p>
 * The tree follows the store: it is rebuilt when any entity is written and when any transaction
 * commits, and again each time the tray slides out ({@link #refresh()}).
 */
public class UnpublishedChangesController {

    private static final Logger LOG = LoggerFactory.getLogger(UnpublishedChangesController.class);

    private static final PseudoClass SECTION_ROW = PseudoClass.getPseudoClass("section-row");
    private static final PseudoClass MODULE_ROW = PseudoClass.getPseudoClass("module-row");
    private static final PseudoClass GROUP_ROW = PseudoClass.getPseudoClass("group-row");
    private static final PseudoClass CHANGE_ROW = PseudoClass.getPseudoClass("change-row");

    /**
     * How far a change's row steps in under the row it is on. The headings above it (section,
     * module, component) all start at the tray's left edge and are told apart by how they are
     * drawn: stepping each of them in as well would take a fifth of the tray's width from the names.
     */
    private static final double NESTING_INDENT = 14;

    @FXML
    private Label countLabel;

    @FXML
    private TreeView<UnpublishedRow> changesTreeView;

    @FXML
    private VBox emptyStateBox;

    @FXML
    private Label emptyTitle;

    @FXML
    private Label emptyText;

    @FXML
    private ComboBox<ConceptEntity> pathComboBox;

    @FXML
    private TextField noteTextField;

    @FXML
    private Button discardAllButton;

    @FXML
    private Button publishAllButton;

    private final ViewProperties viewProperties;
    private final UUID journalTopic;
    private final Consumer<ChapterKlWindow<Pane>> windowHost;
    private final EvtBus eventBus = EvtBusFactory.getDefaultEvtBus();

    private final ReadOnlyIntegerWrapper changeCount = new ReadOnlyIntegerWrapper(this, "changeCount", 0);
    private final BooleanProperty anyDiscardable = new SimpleBooleanProperty(this, "anyDiscardable", false);
    private final ReadOnlyIntegerWrapper groupCount = new ReadOnlyIntegerWrapper(this, "groupCount", 0);

    /** True while a publish or discard runs; the footer and row actions wait for it. */
    private final BooleanProperty busy = new SimpleBooleanProperty(this, "busy", false);

    /** Coalesces the store's notifications into one refresh per FX pulse. */
    private final AtomicBoolean refreshQueued = new AtomicBoolean();

    /** Refreshes are worked out on a pool and can finish out of order; the one asked for last is shown. */
    private final LatestRequest refreshes = new LatestRequest();

    /** Held by this field: the entity provider keeps its subscribers by weak reference. */
    private final FlowSubscriber<Long> entityChangeSubscriber = new FlowSubscriber<>(_ -> scheduleRefresh());

    private final Subscriber<CommitEvent> commitSubscriber = _ -> scheduleRefresh();

    /** Held by this field, as its broadcaster holds it weakly. */
    private final dev.ikm.tinkar.common.util.broadcast.Subscriber<Set<Long>> unsentChangeSubscriber = _ -> scheduleRefresh();

    /** What the empty list says when everything is published. */
    private String everythingIsPublished;
    private String whatShowsUpHere;

    /** The changes shown, flat; the tree sections and groups them. */
    private List<UnpublishedChange> changes = List.of();

    /**
     * The component headings shown, in the tree's order through every section; the review window
     * steps through them.
     */
    private List<Heading> headings = List.of();

    /** Each heading's tree item, which the review window selects. */
    private final Map<Heading.Key, TreeItem<UnpublishedRow>> headingItems = new HashMap<>();

    /** The review window while it is open. */
    private ChangeReviewKlWindow reviewWindow;

    /** The heading on the review page, and where it was among the headings when shown. */
    private Heading.Key reviewedKey;
    private int reviewedIndex;

    /**
     * Sections and modules the user folded; a rebuilt tree folds them again. They start unfolded,
     * so every reach with changes shows what is written in it.
     */
    private final Set<Reach> foldedSections = EnumSet.noneOf(Reach.class);
    private final Set<Long> foldedModules = new HashSet<>();

    /** Groups the user unfolded; a rebuilt tree unfolds them again. Groups start folded. */
    private final Set<Heading.Key> expandedGroups = new HashSet<>();

    /**
     * Rows under a heading the user folded; a rebuilt tree folds them again. They start
     * unfolded, so an unfolded group shows everything on its component at once.
     */
    private final Set<Long> foldedRows = new HashSet<>();

    private final TreeItem<UnpublishedRow> treeRoot = new TreeItem<>();

    /**
     * @param viewProperties the journal's view, on which the rows' description texts are read
     * @param journalTopic   the journal's event topic, on which a row's Open opens its window
     * @param windowHost     adds a window to the journal's workspace; the review window goes there
     */
    public UnpublishedChangesController(ViewProperties viewProperties, UUID journalTopic,
                                        Consumer<ChapterKlWindow<Pane>> windowHost) {
        this.viewProperties = viewProperties;
        this.journalTopic = journalTopic;
        this.windowHost = windowHost;
    }

    @FXML
    private void initialize() {
        changesTreeView.setRoot(treeRoot);
        changesTreeView.setShowRoot(false);
        changesTreeView.setCellFactory(_ -> new UnpublishedRowCell());

        countLabel.textProperty().bind(Bindings.createStringBinding(() -> {
            int n = changeCount.get();
            int g = groupCount.get();
            if (n == 0) {
                return "0";
            }
            // A saved set can have hundreds of thousands of memberships: the count is grouped by thousands.
            return String.format("%,d in %,d", n, g) + (g == 1 ? " component" : " components");
        }, changeCount, groupCount));

        BooleanBinding nothingToPublish = changeCount.isEqualTo(0);
        emptyStateBox.visibleProperty().bind(nothingToPublish);
        emptyStateBox.managedProperty().bind(nothingToPublish);
        changesTreeView.visibleProperty().bind(nothingToPublish.not());
        changesTreeView.managedProperty().bind(nothingToPublish.not());

        BooleanBinding footerIdle = nothingToPublish.or(busy);
        noteTextField.disableProperty().bind(footerIdle);
        discardAllButton.disableProperty().bind(footerIdle.or(anyDiscardable.not()));
        publishAllButton.disableProperty().bind(footerIdle);
        pathComboBox.disableProperty().bind(busy);

        setupPublishTo();
        everythingIsPublished = emptyTitle.getText();
        whatShowsUpHere = emptyText.getText();

        Entity.provider().addSubscriberWithWeakReference(entityChangeSubscriber);
        eventBus.subscribe(FrameworkTopics.COMMIT_TOPIC, CommitEvent.class, commitSubscriber);
        UnsentChanges.addSubscriberWithWeakReference(unsentChangeSubscriber);
        refresh();
    }

    /** Stops following the store; called when the journal window shuts down. */
    public void shutdown() {
        Entity.provider().removeSubscriber(entityChangeSubscriber);
        eventBus.unsubscribe(FrameworkTopics.COMMIT_TOPIC, CommitEvent.class, commitSubscriber);
        UnsentChanges.removeSubscriber(unsentChangeSubscriber);
    }

    /** How many components have an unpublished version; the sidebar badge shows it. */
    public ReadOnlyIntegerProperty changeCountProperty() {
        return changeCount.getReadOnlyProperty();
    }

    // ---- Publish to: module and path ----------------------------------------------------------

    /**
     * The "Publish to" line's path: the leaf paths of the view, in a quiet combo box that starts on
     * the journal's edit coordinate (its default path). The path chosen applies to everything listed
     * when it is published. The module is not chosen here: each change is published in the module it
     * is written in, which the tree names above it ({@link UnpublishedModule}).
     */
    private void setupPublishTo() {
        StringConverter<ConceptEntity> byDescription = new StringConverter<>() {
            @Override
            public String toString(ConceptEntity concept) {
                return concept == null ? "" : UnpublishedChange.text(concept.nid(), "Unnamed", viewProperties.calculator());
            }

            @Override
            public ConceptEntity fromString(String string) {
                return null;
            }
        };
        pathComboBox.setConverter(byDescription);
        pathComboBox.setCellFactory(_ -> new ListCell<>() {
            @Override
            protected void updateItem(ConceptEntity concept, boolean empty) {
                super.updateItem(concept, empty);
                setText(empty || concept == null ? null : byDescription.toString(concept));
            }
        });
        pathComboBox.setTooltip(new Tooltip("Change the path to publish on"));

        ObservableEditCoordinate editCoordinate = viewProperties.nodeView().editCoordinate();
        ConceptFacade defaultPath = editCoordinate.defaultPathProperty().get();

        TinkExecutor.threadPool().execute(() -> {
            ViewCalculator navigation = ViewCoordinateHelper.createNavigationCalculatorWithPatternNidsLatest(
                    viewProperties, KernelPattern.STATED_NAVIGATION_PATTERN.nid());
            List<ConceptEntity> paths = sortedByName(NavigationReads.leafDescendantsOf(navigation, KometConcept.PATH));
            Platform.runLater(() -> {
                pathComboBox.getItems().setAll(paths);
                select(pathComboBox, defaultPath);
            });
        });
    }

    private List<ConceptEntity> sortedByName(Collection<ConceptEntity> concepts) {
        List<ConceptEntity> sorted = new ArrayList<>(concepts);
        sorted.sort(Comparator.comparing(
                concept -> UnpublishedChange.text(concept.nid(), "", viewProperties.calculator()),
                String.CASE_INSENSITIVE_ORDER));
        return sorted;
    }

    /** Selects the item with the facade's nid; a default not among the items is added to them. */
    private static void select(ComboBox<ConceptEntity> comboBox, ConceptFacade facade) {
        if (facade == null) {
            return;
        }
        for (ConceptEntity item : comboBox.getItems()) {
            if (item.nid() == facade.nid()) {
                comboBox.getSelectionModel().select(item);
                return;
            }
        }
        Entity<?> entity = EntityHandle.get(facade.nid()).orNull();
        if (entity instanceof ConceptEntity<?> concept) {
            comboBox.getItems().add(concept);
            comboBox.getSelectionModel().select(concept);
        }
    }

    // ---- Refresh ------------------------------------------------------------------------------

    /**
     * Rebuilds the tree from the open transactions, off the FX thread, and shows the result, unless
     * a refresh asked for later has shown its own already: two changes saved one straight after
     * the other each ask for a refresh, and the first to be asked for can be the last to finish.
     */
    public void refresh() {
        long request = refreshes.next();
        TinkExecutor.threadPool().execute(() -> {
            List<UnpublishedChange> collected = collect();
            // Each module's reach is read from the store, so the sections are worked out here too.
            List<UnpublishedSection> sections = UnpublishedSection.sectionsOf(collected, viewProperties.calculator());
            Platform.runLater(() -> {
                if (refreshes.accept(request)) {
                    show(collected, sections);
                }
            });
        });
    }

    private void scheduleRefresh() {
        if (refreshQueued.compareAndSet(false, true)) {
            Platform.runLater(() -> {
                refreshQueued.set(false);
                refresh();
            });
        }
    }

    /**
     * The components with an uncommitted version in any open transaction, one row each. A
     * transaction's stamps are components of it too and are not changes; a component whose
     * version left the transaction (withdrawn, or published on its own) is not either. After them,
     * the components with a version that did not reach the IKE Service.
     */
    private List<UnpublishedChange> collect() {
        Map<Long, Entity<?>> byNid = new LinkedHashMap<>();
        for (Transaction transaction : Transaction.activeTransactions()) {
            transaction.forEachComponentInTransaction(nid -> {
                if (byNid.containsKey(nid)) {
                    return;
                }
                Entity<?> entity = EntityHandle.get(nid).orNull();
                if (entity == null || entity instanceof StampEntity<?> || !entity.uncommitted()) {
                    return;
                }
                byNid.put(nid, entity);
            });
        }
        for (long nid : UnsentChanges.componentNids()) {
            Entity<?> entity = byNid.containsKey(nid) ? null : EntityHandle.get(nid).orNull();
            if (entity != null && !(entity instanceof StampEntity<?>) && UnsentChanges.isUnsent(entity)) {
                byNid.put(nid, entity);
            }
        }
        // The many memberships of one set are counted on its heading, not described one by one.
        return UnpublishedChange.allOf(byNid.values(), viewProperties.calculator());
    }

    private void show(List<UnpublishedChange> collected, List<UnpublishedSection> sections) {
        changes = collected;
        List<Heading> shown = new ArrayList<>();
        headingItems.clear();
        List<TreeItem<UnpublishedRow>> items = new ArrayList<>();
        for (UnpublishedSection section : sections) {
            TreeItem<UnpublishedRow> sectionItem = new RowItem(section);
            for (UnpublishedModule module : section.modules()) {
                TreeItem<UnpublishedRow> moduleItem = new RowItem(module);
                for (UnpublishedGroup group : module.groups()) {
                    Heading heading = new Heading(module, group);
                    TreeItem<UnpublishedRow> groupItem = new RowItem(group);
                    for (UnpublishedChange row : group.rows()) {
                        groupItem.getChildren().add(itemOf(row));
                    }
                    keepFold(groupItem, heading.key(), expandedGroups, true);
                    moduleItem.getChildren().add(groupItem);
                    headingItems.put(heading.key(), groupItem);
                    shown.add(heading);
                }
                keepFold(moduleItem, module.nid(), foldedModules, false);
                sectionItem.getChildren().add(moduleItem);
            }
            keepFold(sectionItem, section.reach(), foldedSections, false);
            items.add(sectionItem);
        }
        treeRoot.getChildren().setAll(items);
        headings = List.copyOf(shown);
        showEmptyText();
        anyDiscardable.set(collected.stream().anyMatch(UnpublishedChange::discardable));
        changeCount.set(collected.size());
        // A component with changes written in two modules has two headings, and is one component.
        groupCount.set((int) shown.stream().mapToLong(heading -> heading.group().nid()).distinct().count());
        followReview();
    }

    /** An empty list says that everything is published only when the IKE Service, if there is one, has it all. */
    private void showEmptyText() {
        UnsentChanges.Rest rest = UnsentChanges.rest();
        emptyTitle.setText(switch (rest) {
            case NONE -> everythingIsPublished;
            case SENDING -> ServiceMessages.PUBLISHING;
            case ONLY_IN_KOMET -> ServiceMessages.NOTHING_TO_PUBLISH;
        });
        emptyText.setText(switch (rest) {
            case NONE -> whatShowsUpHere;
            case SENDING -> "";
            case ONLY_IN_KOMET -> ServiceMessages.ONLY_IN_KOMET;
        });
    }

    /** A row's tree item, with the changes nested under it; one with children remembers its fold. */
    private TreeItem<UnpublishedRow> itemOf(UnpublishedChange row) {
        TreeItem<UnpublishedRow> item = new RowItem(row);
        for (UnpublishedChange child : row.children()) {
            item.getChildren().add(itemOf(child));
        }
        if (!row.children().isEmpty()) {
            // Unfolded to start with, so an unfolded group shows everything on its component at once.
            keepFold(item, row.nid(), foldedRows, false);
        }
        return item;
    }

    /**
     * Folds or unfolds an item as the user last left it, and from then on keeps what they do to it.
     *
     * @param item         the item
     * @param key          what the item is, from one rebuilt tree to the next
     * @param changed      the keys of the items the user changed from how they start
     * @param startsFolded true for an item that starts folded, false for one that starts unfolded
     */
    private static <K> void keepFold(TreeItem<UnpublishedRow> item, K key, Set<K> changed, boolean startsFolded) {
        item.setExpanded(changed.contains(key) == startsFolded);
        item.expandedProperty().subscribe(expanded -> {
            if (expanded == startsFolded) {
                changed.add(key);
            } else {
                changed.remove(key);
            }
        });
    }

    // ---- Review window ------------------------------------------------------------------------

    /**
     * Opens the review window, or fronts it, on the row's component: a group itself, or the
     * group a change is under. A section and a module are not components, and have no page.
     */
    private void review(UnpublishedRow row) {
        int index = switch (row) {
            case UnpublishedGroup group -> indexOfHeading(group);
            case UnpublishedChange change -> indexOfHeadingContaining(change.nid());
            case UnpublishedSection _, UnpublishedModule _ -> -1;
        };
        if (index < 0) {
            return;
        }
        if (reviewWindow == null || !reviewWindow.isShowing()) {
            // None open, or the workspace let it go without the close button: a fresh one.
            reviewWindow = new ChangeReviewKlWindow(viewProperties, reviewActions);
            reviewWindow.busyProperty().bind(busy);
            windowHost.accept(reviewWindow);
        } else {
            reviewWindow.toFront();
        }
        showInReview(index);
    }

    /**
     * Diffs the group's changes and shows the page; the tray selects the row. The diffs are read
     * from each component's live change chronology, which lives on the FX thread, so they are
     * built here rather than off it.
     */
    private void showInReview(int index) {
        Heading heading = headings.get(index);
        UnpublishedGroup group = heading.group();
        int total = headings.size();
        int changeTotal = changes.size();
        reviewedKey = heading.key();
        reviewedIndex = index;
        ViewCalculator calculator = viewProperties.calculator();
        // The memberships a set's heading counts are not diffed one by one: the page says how many there are.
        List<ChangeDiff> diffs = group.changes().stream().filter(change -> !change.counted())
                .map(change -> ChangeDiff.of(change, calculator)).toList();
        String author = diffs.isEmpty() ? "" : calculator.getDescriptionTextOrNid(diffs.getFirst().after().authorNid());
        reviewWindow.show(new ChangeReviewKlWindow.Page(group, diffs, index, total, changeTotal, author));
        selectHeadingRow(heading.key());
    }

    /**
     * Keeps the open review window on the rebuilt tree: the same heading when it is still
     * listed (its changes may differ), else the one now at its place, or the last; nothing left
     * closes the window.
     */
    private void followReview() {
        if (reviewWindow == null) {
            return;
        }
        if (headings.isEmpty()) {
            closeReview();
            return;
        }
        int index = indexOfHeading(reviewedKey);
        showInReview(index < 0 ? Math.min(reviewedIndex, headings.size() - 1) : index);
    }

    private int indexOfHeading(Heading.Key key) {
        for (int i = 0; i < headings.size(); i++) {
            if (headings.get(i).key().equals(key)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * The heading a row shows. The row's group is the one the heading was built with, so it is
     * found as that object: a component with changes written in two modules has two groups.
     */
    private int indexOfHeading(UnpublishedGroup group) {
        for (int i = 0; i < headings.size(); i++) {
            if (headings.get(i).group() == group) {
                return i;
            }
        }
        return -1;
    }

    /** The heading listing the change with the nid, at any depth under it; a change is under one. */
    private int indexOfHeadingContaining(long nid) {
        for (int i = 0; i < headings.size(); i++) {
            for (UnpublishedChange change : headings.get(i).group().changes()) {
                if (change.nid() == nid) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** Selects the heading's row, unfolding the module and the section above it so it shows. */
    private void selectHeadingRow(Heading.Key key) {
        TreeItem<UnpublishedRow> item = headingItems.get(key);
        if (item == null) {
            return;
        }
        for (TreeItem<UnpublishedRow> above = item.getParent(); above != null && above != treeRoot; above = above.getParent()) {
            above.setExpanded(true);
        }
        changesTreeView.getSelectionModel().select(item);
        changesTreeView.scrollTo(changesTreeView.getRow(item));
    }

    private void closeReview() {
        ChangeReviewKlWindow window = reviewWindow;
        reviewWindow = null;
        window.close();
    }

    private final ChangeReviewKlWindow.Actions reviewActions = new ChangeReviewKlWindow.Actions() {
        @Override
        public void previous() {
            if (reviewedIndex > 0) {
                showInReview(reviewedIndex - 1);
            }
        }

        @Override
        public void next() {
            if (reviewedIndex < headings.size() - 1) {
                showInReview(reviewedIndex + 1);
            }
        }

        @Override
        public void open(UnpublishedGroup group) {
            UnpublishedChangesController.this.open(group);
        }

        @Override
        public void publish(UnpublishedGroup group) {
            UnpublishedChangesController.this.publish(group.changes());
        }

        @Override
        public void discard(UnpublishedGroup group) {
            UnpublishedChangesController.this.discard(group.changes());
        }

        @Override
        public void close() {
            closeReview();
        }
    };

    // ---- Publish all / Discard all ------------------------------------------------------------

    @FXML
    private void publishAll() {
        String note = noteTextField.getText() == null ? "" : noteTextField.getText().strip();
        List<Callable<?>> tasks = new ArrayList<>();
        tasks.add(createRestampTask(changes));
        for (Transaction transaction : transactionsHoldingAnyOf(nidsOf(discardable(changes)))) {
            if (!note.isEmpty()) {
                transaction.setTransactionName(note);
            }
            tasks.add(new CommitTransactionTask(transaction));
        }
        runTasks(withUnsentSentAgain(tasks, changes));
    }

    @FXML
    private void discardAll() {
        List<UnpublishedChange> discarded = discardable(changes);
        if (!confirmDiscard("Discard all changes", counted(discarded.size(), "unpublished change"),
                changes.size() - discarded.size())) {
            return;
        }
        List<Callable<?>> tasks = new ArrayList<>();
        for (Transaction transaction : transactionsHoldingAnyOf(nidsOf(discarded))) {
            tasks.add(new CancelTransactionTask(transaction));
        }
        runTasks(tasks);
    }

    /**
     * Asks before changes that are not all in view are discarded.
     *
     * @param title the dialog's title
     * @param what  the changes, counted: "12 unpublished changes"
     * @param kept  how many more there are that only wait for the IKE Service, which stay
     * @return true when the person said to discard them
     */
    private boolean confirmDiscard(String title, String what, int kept) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Discard " + what + "? The edits are lost and cannot be recovered."
                        + (kept == 0 ? "" : "\n\n" + ServiceMessages.keptByDiscard(kept)),
                ButtonType.CANCEL, ButtonType.OK);
        confirm.setTitle(title);
        confirm.setHeaderText(null);
        confirm.initOwner(changesTreeView.getScene().getWindow());
        return confirm.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    /** A count with its noun: "1 unpublished change", "12 unpublished changes". */
    private static String counted(int count, String one) {
        return String.format("%,d", count) + " " + one + (count == 1 ? "" : "s");
    }

    /** Those with a version not committed yet; the others are committed and only wait for the IKE Service. */
    private static List<UnpublishedChange> discardable(Collection<UnpublishedChange> changes) {
        return changes.stream().filter(UnpublishedChange::discardable).toList();
    }

    private static Set<Long> nidsOf(Collection<UnpublishedChange> changes) {
        Set<Long> nids = new HashSet<>();
        changes.forEach(change -> nids.add(change.nid()));
        return nids;
    }

    /**
     * The open transactions holding any of the components. A transaction with none of them (one
     * a window opened and saved nothing in yet) is left to its window.
     */
    private static List<Transaction> transactionsHoldingAnyOf(Set<Long> nids) {
        List<Transaction> transactions = new ArrayList<>();
        for (Transaction transaction : Transaction.activeTransactions()) {
            if (holdsAnyOf(transaction, nids)) {
                transactions.add(transaction);
            }
        }
        return transactions;
    }

    private static boolean holdsAnyOf(Transaction transaction, Set<Long> nids) {
        boolean[] holds = {false};
        transaction.forEachComponentInTransaction(nid -> holds[0] |= nids.contains(nid));
        return holds[0];
    }

    /**
     * The tasks that publish the changes, and after them one that sends again what an earlier publish
     * did not get to the IKE Service, as a window's Publish does. Not tried when this one just failed.
     */
    private static List<Callable<?>> withUnsentSentAgain(List<Callable<?>> publishing, Collection<UnpublishedChange> selection) {
        Set<Long> nids = nidsOf(selection);
        return List.of(() -> {
            CommitCheck check = CommitCheck.start();
            for (Callable<?> task : publishing) {
                task.call();
            }
            if (!check.failed()) {
                UnsentChanges.sendAgain(nids.stream().<Entity<?>>map(nid -> EntityHandle.get(nid).orNull())
                        .filter(Objects::nonNull).toList());
            }
            return null;
        });
    }

    /**
     * Runs the tasks in order on the shared pool, then rebuilds the tree. The store's own
     * notifications rebuild it too; this one also clears the note and releases the footer.
     */
    private void runTasks(List<? extends Callable<?>> tasks) {
        busy.set(true);
        TinkExecutor.threadPool().execute(() -> {
            try {
                for (Callable<?> task : tasks) {
                    task.call();
                }
            } catch (Exception e) {
                // The store or a transaction refused the ending: report it, and show what is left.
                LOG.error("Ending unpublished changes failed", e);
                AlertStreams.getRoot().dispatch(AlertObject.makeError(e));
            }
            Platform.runLater(() -> {
                busy.set(false);
                noteTextField.clear();
                refresh();
            });
        });
    }

    // ---- Onto the chosen path, each in its own module -----------------------------------------

    /**
     * A task that moves every uncommitted version of the changes onto the path chosen in the footer,
     * where it is on another, each in the module it is written in ({@link PublishStamps#moveToPath}).
     * The commit that follows finalizes the new stamps with the rest.
     */
    private Callable<Void> createRestampTask(List<UnpublishedChange> toPublish) {
        ConceptEntity path = pathComboBox.getValue();
        if (path == null) {
            return () -> null;
        }
        long pathNid = path.nid();
        List<UnpublishedChange> snapshot = List.copyOf(toPublish);
        return () -> {
            for (UnpublishedChange change : snapshot) {
                PublishStamps.moveToPath(change.nid(), pathNid);
            }
            return null;
        };
    }

    // ---- One row, one group -------------------------------------------------------------------

    /** The tasks that publish some changes apart from the rest; see {@link #createEndingTasks}. */
    private List<Callable<?>> createPublishTasks(Collection<UnpublishedChange> selection) {
        return createEndingTasks(selection, true);
    }

    /** The tasks that discard some changes apart from the rest; see {@link #createEndingTasks}. */
    private List<Callable<?>> createDiscardTasks(Collection<UnpublishedChange> selection) {
        return createEndingTasks(selection, false);
    }

    /**
     * Creates the tasks that end some changes apart from the rest: their transactions whole when
     * those hold nothing else listed, else each uncommitted version on its own
     * ({@link CommitVersionTask}, {@link CancelVersionTask}), which moves it out of its shared
     * transaction first. A window's transaction can span two headings: a semantic a window creates
     * on one of its component's semantics is listed under that semantic, not under the window's
     * component.
     *
     * @param selection the changes to end
     * @param commit    true to commit (publish) them, false to cancel (discard) them
     */
    private List<Callable<?>> createEndingTasks(Collection<UnpublishedChange> selection, boolean commit) {
        Set<Long> selected = nidsOf(discardable(selection));
        Set<Long> others = nidsOf(discardable(changes));
        others.removeAll(selected);
        List<Transaction> transactions = transactionsHoldingAnyOf(selected);
        List<Callable<?>> tasks = new ArrayList<>();
        if (transactions.stream().noneMatch(transaction -> holdsAnyOf(transaction, others))) {
            for (Transaction transaction : transactions) {
                tasks.add(commit ? new CommitTransactionTask(transaction) : new CancelTransactionTask(transaction));
            }
            return tasks;
        }
        for (UnpublishedChange change : selection) {
            Entity<?> entity = EntityHandle.get(change.nid()).expectEntity();
            for (EntityVersion version : entity.versions()) {
                if (!version.uncommitted()) {
                    continue;
                }
                tasks.add(switch (version) {
                    case ConceptVersionRecord concept ->
                            commit ? new CommitVersionTask(concept) : new CancelVersionTask(concept);
                    case SemanticVersionRecord semantic ->
                            commit ? new CommitVersionTask(semantic) : new CancelVersionTask(semantic);
                    case PatternVersionRecord pattern ->
                            commit ? new CommitVersionTask(pattern) : new CancelVersionTask(pattern);
                    default -> throw new IllegalStateException("Not a concept, semantic or pattern version: " + version);
                });
            }
        }
        return tasks;
    }

    private void publish(Collection<UnpublishedChange> selection) {
        List<Callable<?>> tasks = new ArrayList<>();
        tasks.add(createRestampTask(new ArrayList<>(selection)));
        tasks.addAll(createPublishTasks(selection));
        runTasks(withUnsentSentAgain(tasks, selection));
    }

    private void discard(Collection<UnpublishedChange> selection) {
        runTasks(createDiscardTasks(selection));
    }

    /**
     * Discards a row's changes. A section's or a module's are many and not all in view, so the
     * person is asked first, as Discard all asks; a component's or a change's are discarded as they
     * are named in the menu.
     */
    private void discardRow(UnpublishedRow row) {
        List<UnpublishedChange> selection = discardable(row.changes());
        int kept = row.changes().size() - selection.size();
        boolean confirmed = switch (row) {
            case UnpublishedSection section -> confirmDiscard("Discard " + section.reach().word() + " changes",
                    counted(selection.size(), "unpublished " + section.reach().word() + " change"), kept);
            case UnpublishedModule module -> confirmDiscard("Discard a module’s changes",
                    counted(selection.size(), "unpublished change") + " written in " + module.title(), kept);
            case UnpublishedGroup _, UnpublishedChange _ -> true;
        };
        if (confirmed) {
            discard(selection);
        }
    }

    /** The component a row opens: a change's own, or a heading's. A section and a module open nothing. */
    private static Entity<?> componentOf(UnpublishedRow row) {
        return switch (row) {
            case UnpublishedChange change -> change.entity();
            case UnpublishedGroup group -> group.component();
            case UnpublishedSection _, UnpublishedModule _ -> null;
        };
    }

    private void open(UnpublishedRow row) {
        Entity<?> component = componentOf(row);
        if (component == null) {
            return;
        }
        switch (UnpublishedChange.Type.of(component)) {
            case CONCEPT -> eventBus.publish(journalTopic, new MakeKLWindowEvent(this,
                    MakeKLWindowEvent.OPEN_STANDARD_WINDOW, component, StandardEditorWindows.CONCEPT_WINDOW));
            case PATTERN -> eventBus.publish(journalTopic, new MakeKLWindowEvent(this,
                    MakeKLWindowEvent.OPEN_STANDARD_WINDOW, component, StandardEditorWindows.PATTERN_WINDOW));
            case SEMANTIC -> eventBus.publish(journalTopic, new MakeGenEditingWindowEvent(this,
                    MakeGenEditingWindowEvent.OPEN_GEN_EDIT, component, viewProperties));
        }
    }

    /**
     * Opens the row's component in its classic window: the journal answers the component event
     * with the classic Concept, Pattern or Semantic window.
     */
    private void openClassic(UnpublishedRow row) {
        Entity<?> component = componentOf(row);
        if (component == null) {
            return;
        }
        eventBus.publish(journalTopic, new MakeConceptWindowEvent(this,
                MakeConceptWindowEvent.OPEN_ENTITY_COMPONENT, component));
    }

    /***************************************************************************
     *                                                                         *
     * Supporting Classes                                                      *
     *                                                                         *
     **************************************************************************/

    /**
     * A component heading in its place in the tree. A component with changes written in two modules
     * heads a group under each, so a heading is told apart by its module and its component.
     *
     * @param module the module the heading is under
     * @param group  the component's changes written in that module
     */
    private record Heading(UnpublishedModule module, UnpublishedGroup group) {

        /** What a heading is, from one rebuilt tree to the next. */
        record Key(long moduleNid, long nid) {
        }

        Key key() {
            return new Key(module.nid(), group.nid());
        }
    }

    /**
     * A row's tree item, which is never a leaf, even with nothing under it. The tree cell skin
     * reserves an 18 px disclosure slot on leaf rows but uses the (zero-width) disclosure node on
     * the others, so a row with nothing under it would sit 18 px right of the rows of its level
     * that fold. The row's own fold arrow shows only when there is something to fold.
     */
    private static final class RowItem extends TreeItem<UnpublishedRow> {

        RowItem(UnpublishedRow row) {
            super(row);
        }

        @Override
        public boolean isLeaf() {
            return false;
        }
    }

    /**
     * A tree row. A section: the reach over who gets its changes, the count of its changes, and
     * the menu. A module: its name, the count of the changes written in it, and the menu. A group:
     * the component's badge, its kind tag (Edited when only semantics on it changed), the count of
     * semantic changes under it (none for a component changed on its own), and the menu. A change:
     * the badge over what the component is, the kind tag, and the menu. The badge is a
     * {@link KonceptBadge} named by the row's title: identicon, kind sigil and name, so two
     * components of one name are told apart by their identicons, and the row drags, copies and
     * pops out like a badge anywhere else. Every row keeps the fold gutter so the rows of one
     * level line up; a row with something under it shows the arrow.
     */
    private final class UnpublishedRowCell extends TreeCell<UnpublishedRow> {

        private final HBox row = new HBox();
        /** The group's fold arrow, drawn in the row so it centres with it; the skin's own is hidden. */
        private final Region caret = new Region();
        /**
         * The caret's click target: the heading's left gutter, larger than the triangle so it is easy
         * to hit. Its size comes from the stylesheet.
         */
        private final StackPane caretHitArea = new StackPane(caret);
        /** The badge over the subtitle; the badge is rebuilt when the row's component changes. */
        private final VBox text = new VBox();
        /** A section's or a module's heading, in the badge's place: its name, over what a section says. */
        private final VBox headingText = new VBox();
        private final Label headingTitle = new Label();
        private final Label headingSays = new Label();
        /** What the heading means, in full; its text follows the row. */
        private final Tooltip headingTooltip = new Tooltip();
        private KonceptBadge badge;
        private long badgeNid = Long.MIN_VALUE;
        private final Label subtitle = new Label();
        private final Label kindTag = new Label();
        private final Label count = new Label();
        private final Button menuButton = new Button();
        private final ContextMenu menu = new ContextMenu();
        private final MenuItem openItem = new MenuItem("Open");
        private final SeparatorMenuItem openSeparator = new SeparatorMenuItem();
        private final MenuItem publishItem = new MenuItem();
        private final MenuItem discardItem = new MenuItem();

        UnpublishedRowCell() {
            // A cell of no preferred width never widens the tree past its tray: the row takes the
            // tree's width and the labels ellipsize within it.
            setPrefWidth(0);
            // The cell has no text beside its row. Said so, the cell asks the row how tall it is
            // at the cell's own width, which a heading that wraps onto a second line needs; left
            // as it starts, the cell first takes the row's preferred width off the width it asks
            // with, as if text were to follow the row.
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            // The skin's disclosure node sits at the top of a tall row; an empty, invisible one
            // takes no space, and the row draws its own fold arrow, centred with the rest of it.
            Region noDisclosure = new Region();
            noDisclosure.setVisible(false);
            noDisclosure.setManaged(false);
            setDisclosureNode(noDisclosure);
            row.getStyleClass().add("unpublished-row");
            caret.getStyleClass().add("group-caret");
            caret.setMouseTransparent(true);
            caretHitArea.getStyleClass().add("group-caret-hit-area");
            caretHitArea.setPickOnBounds(true);
            caretHitArea.setOnMouseClicked(event -> {
                if (event.getButton() == MouseButton.PRIMARY && getTreeItem() != null) {
                    getTreeItem().setExpanded(!getTreeItem().isExpanded());
                    event.consume();
                }
            });
            subtitle.getStyleClass().add("change-subtitle");
            kindTag.getStyleClass().add("kind-tag");
            count.getStyleClass().add("group-count");

            text.getStyleClass().add("change-text");
            // An untitled change has the one line, centred in the height its two-line neighbours take.
            text.setAlignment(Pos.CENTER_LEFT);
            // The badge is a pill: it takes its own width, up to the column's, rather than being
            // stretched across the row; past the column's width its name ellipsizes.
            text.setFillWidth(false);
            HBox.setHgrow(text, Priority.ALWAYS);
            // Only the text gives way when the row is narrow; the chips keep their full width.
            text.setMinWidth(0);
            for (Region fixed : List.of(caretHitArea, kindTag, count, menuButton)) {
                fixed.setMinWidth(Region.USE_PREF_SIZE);
            }
            subtitle.setMinWidth(0);
            subtitle.setMaxWidth(Double.MAX_VALUE);

            headingText.getStyleClass().add("heading-text");
            headingText.setAlignment(Pos.CENTER_LEFT);
            headingTitle.getStyleClass().add("heading-title");
            headingSays.getStyleClass().add("heading-says");
            headingText.getChildren().addAll(headingTitle, headingSays);
            HBox.setHgrow(headingText, Priority.ALWAYS);
            // As the text of a component's row: only the heading gives way when the row is narrow.
            headingText.setMinWidth(0);
            for (Label line : List.of(headingTitle, headingSays)) {
                line.setMinWidth(0);
                line.setMaxWidth(Double.MAX_VALUE);
                // A heading too long for the tray at a larger text size goes onto a second line
                // rather than being cut short; only a name with no space to break at gives way.
                line.setWrapText(true);
            }
            Tooltip.install(headingText, headingTooltip);

            Region kebab = new Region();
            kebab.getStyleClass().addAll("icon", "kebab-icon");
            menuButton.setGraphic(kebab);
            menuButton.getStyleClass().add("row-menu-button");
            menuButton.setFocusTraversable(false);
            menuButton.setOnAction(_ -> menu.show(menuButton, Side.BOTTOM, 0, 0));

            menu.getStyleClass().add("klcontext-menu");
            menu.getItems().addAll(openItem, openSeparator, publishItem, discardItem);
            openItem.setOnAction(_ -> open(getItem()));
            publishItem.setOnAction(_ -> publish(getItem().changes()));
            discardItem.setOnAction(_ -> discardRow(getItem()));

            row.getChildren().addAll(caretHitArea, headingText, text, kindTag, count, menuButton);
            row.setOnMouseClicked(event -> {
                // A double-click on a section or a module only folds it, which the tree does itself.
                boolean component = getItem() instanceof UnpublishedGroup || getItem() instanceof UnpublishedChange;
                if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2 && component) {
                    // Alt + double-click opens the component in its classic window instead
                    if (event.isAltDown()) {
                        openClassic(getItem());
                    } else {
                        review(getItem());
                    }
                    event.consume();
                }
            });
        }

        @Override
        protected void updateItem(UnpublishedRow item, boolean empty) {
            super.updateItem(item, empty);
            pseudoClassStateChanged(SECTION_ROW, !empty && item instanceof UnpublishedSection);
            pseudoClassStateChanged(MODULE_ROW, !empty && item instanceof UnpublishedModule);
            pseudoClassStateChanged(GROUP_ROW, !empty && item instanceof UnpublishedGroup);
            pseudoClassStateChanged(CHANGE_ROW, !empty && item instanceof UnpublishedChange);
            if (empty || item == null) {
                setGraphic(null);
                return;
            }
            // Every row keeps the gutter so the rows of a level line up; only one with something
            // to fold shows the arrow and takes clicks there.
            boolean folds = switch (item) {
                case UnpublishedSection _, UnpublishedModule _ -> true;
                case UnpublishedGroup group -> !group.rows().isEmpty();
                case UnpublishedChange change -> !change.children().isEmpty();
            };
            caretHitArea.setVisible(folds);
            HBox.setMargin(caretHitArea, new Insets(0, 0, 0, NESTING_INDENT * depthUnderItsComponent()));
            boolean heading = item instanceof UnpublishedSection || item instanceof UnpublishedModule;
            show(headingText, heading);
            show(text, !heading);
            show(kindTag, !heading);
            openItem.setVisible(!heading);
            openSeparator.setVisible(!heading);
            switch (item) {
                case UnpublishedSection section -> {
                    headingTitle.setText(section.title());
                    headingSays.setText(section.says());
                    show(headingSays, true);
                    headingTooltip.setText(section.explanation());
                    showCount(section.changes().size());
                    publishItem.setText("Publish the " + section.reach().word() + " changes");
                    discardItem.setText("Discard the " + section.reach().word() + " changes…");
                }
                case UnpublishedModule module -> {
                    headingTitle.setText(module.title());
                    show(headingSays, false);
                    headingTooltip.setText(module.explanation());
                    showCount(module.changes().size());
                    publishItem.setText("Publish this module’s changes");
                    discardItem.setText("Discard this module’s changes…");
                }
                case UnpublishedGroup group -> {
                    showBadge(group.nid(), group.title(), group.untitled());
                    // A set's heading says how many members its change adds and retires.
                    String says = Stream.of(group.unsentNote(), group.says()).filter(Objects::nonNull)
                            .collect(Collectors.joining(" · "));
                    subtitle.setText(says);
                    show(subtitle, !says.isEmpty());
                    if (!says.isEmpty()) {
                        text.getStyleClass().remove("one-line");
                    }
                    showTag(group.headingKind().label(), group.headingKind().name().toLowerCase());
                    int n = group.semanticChanges().size();
                    count.setText(String.format("%,d", n));
                    // Every heading keeps the count's room so the tags line up; a zero is not shown.
                    count.setVisible(n > 0);
                    count.setManaged(true);
                    publishItem.setText("Publish this component");
                    discardItem.setText("Discard this component");
                }
                case UnpublishedChange change -> {
                    showBadge(change.nid(), change.title(), change.untitled());
                    subtitle.setText(change.subtitle());
                    show(subtitle, change.showsSubtitle());
                    // A subtitle dropped as a repeat takes its height with it; an untitled change
                    // keeps its two-line neighbours' height, centred.
                    text.getStyleClass().remove("one-line");
                    if (!change.untitled() && !change.showsSubtitle()) {
                        text.getStyleClass().add("one-line");
                    }
                    if (change.unsent()) {
                        showTag(ServiceMessages.NOT_SENT, "not-sent");
                    } else {
                        showTag(change.kind().label(), change.kind().name().toLowerCase());
                    }
                    show(count, false);
                    publishItem.setText("Publish this change");
                    discardItem.setText("Discard this change");
                }
            }
            publishItem.setDisable(busy.get());
            discardItem.setDisable(busy.get() || item.changes().stream().noneMatch(UnpublishedChange::discardable));
            setGraphic(row);
        }

        /** Shows a part of the row, or takes it and its room out of the row. */
        private static void show(Node part, boolean shown) {
            part.setVisible(shown);
            part.setManaged(shown);
        }

        /** A section's or a module's count: how many changes are under it. */
        private void showCount(int changes) {
            count.setText(String.format("%,d", changes));
            show(count, true);
        }

        /**
         * How many rows deep the cell's change is under its component's heading: 1 for a row right
         * under the heading, 0 for the heading itself and for a section or a module.
         */
        private int depthUnderItsComponent() {
            int depth = 0;
            for (TreeItem<UnpublishedRow> at = getTreeItem();
                 at != null && at.getValue() instanceof UnpublishedChange; at = at.getParent()) {
                depth++;
            }
            return depth;
        }

        /**
         * The component's badge, named by the row's title rather than the view's name for it: the
         * title is read from the store each refresh, so a concept named since the view first saw
         * it is named here too ({@link UnpublishedChange#text}), and a dialect says its
         * acceptability rather than its nid. The name is muted when it only says what the
         * component is because it has no text. The badge is kept while the cell shows the same
         * component, since building one resolves the component's kind and status on the view.
         */
        private void showBadge(long nid, String title, boolean untitled) {
            if (badge == null || badgeNid != nid) {
                badge = new KonceptBadge(nid, viewProperties);
                // The row already opens its component: the menu's Open, and the chip's Peek.
                badge.setDefinitionPopoutVisible(false);
                // The identicon follows the side panel's setting, for as long as the row is shown.
                badge.showIdenticonProperty().bind(
                        KonceptGlyphSettings.showSidePanelIdenticons().when(KonceptGlyphSettings.liveFor(badge)));
                // As in the concept navigator: in full colour on the hovered and the selected row only.
                badge.identiconMutedProperty().bind(hoverProperty().or(selectedProperty()).not());
                badgeNid = nid;
                if (text.getChildren().isEmpty()) {
                    text.getChildren().addAll(badge, subtitle);
                } else {
                    text.getChildren().set(0, badge);
                }
            }
            badge.setConceptName(title);
            badge.getStyleClass().remove("untitled");
            if (untitled) {
                badge.getStyleClass().add("untitled");
            }
        }

        private void showTag(String text, String styleClass) {
            kindTag.setText(text);
            kindTag.getStyleClass().removeIf(existing -> !existing.equals("kind-tag"));
            kindTag.getStyleClass().add(styleClass);
        }
    }
}
