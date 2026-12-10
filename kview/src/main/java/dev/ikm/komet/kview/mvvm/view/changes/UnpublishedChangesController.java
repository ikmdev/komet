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
import dev.ikm.tinkar.terms.EntityFacade;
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
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * The journal sidebar's unpublished-changes tray: every component with a version saved in an
 * open {@link Transaction}, grouped under the component it is on (a concept or a pattern), and
 * nested under the listed change it is on in turn (a dialect under its description), with a
 * footer that names the modules the changes are written in, which is where each is published
 * ({@link PublishStamps}), and the path to publish on, and publishes (commits) or discards
 * (cancels) them all. Every row leads with the component's {@link KonceptBadge}: its identicon
 * tells two components of the same name apart. A group's or a row's menu publishes or discards
 * just that, or opens the component in its window; a double-click on a row opens the review
 * window ({@link ChangeReviewKlWindow}) on the row's component, which steps through the
 * components in the tray's order.
 * <p>
 * The tree follows the store: it is rebuilt when any entity is written and when any transaction
 * commits, and again each time the tray slides out ({@link #refresh()}).
 */
public class UnpublishedChangesController {

    private static final Logger LOG = LoggerFactory.getLogger(UnpublishedChangesController.class);

    private static final PseudoClass GROUP_ROW = PseudoClass.getPseudoClass("group-row");
    private static final PseudoClass CHANGE_ROW = PseudoClass.getPseudoClass("change-row");

    @FXML
    private Label countLabel;

    @FXML
    private TreeView<UnpublishedRow> changesTreeView;

    @FXML
    private VBox emptyStateBox;

    /** The module the changes are written in, or how many modules when they are in more than one. */
    @FXML
    private Label modulesLabel;

    /** The "Written in" line the modules are on; it is not shown when nothing is listed. */
    @FXML
    private HBox modulesLine;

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

    /** The changes shown, flat; the tree groups them. */
    private List<UnpublishedChange> changes = List.of();

    /** The groups shown, in the tree's order; the review window steps through them. */
    private List<UnpublishedGroup> groups = List.of();

    /** The review window while it is open. */
    private ChangeReviewKlWindow reviewWindow;

    /** The component on the review page, and where it was among the groups when shown. */
    private long reviewedNid;
    private int reviewedIndex;

    /** Groups the user unfolded; a rebuilt tree unfolds them again. Groups start folded. */
    private final Set<Long> expandedGroups = new HashSet<>();

    /**
     * Rows under a heading the user folded; a rebuilt tree folds them again. They start
     * unfolded, so an unfolded group shows everything on its component at once.
     */
    private final Set<Long> foldedRows = new HashSet<>();

    private final TreeItem<UnpublishedRow> treeRoot = new TreeItem<>();

    /** Says where each change is published; its text follows the changes listed. */
    private final Tooltip modulesTooltip = new Tooltip();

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
            return n + " in " + g + (g == 1 ? " component" : " components");
        }, changeCount, groupCount));

        BooleanBinding nothingToPublish = changeCount.isEqualTo(0);
        emptyStateBox.visibleProperty().bind(nothingToPublish);
        emptyStateBox.managedProperty().bind(nothingToPublish);
        changesTreeView.visibleProperty().bind(nothingToPublish.not());
        changesTreeView.managedProperty().bind(nothingToPublish.not());

        BooleanBinding footerIdle = nothingToPublish.or(busy);
        noteTextField.disableProperty().bind(footerIdle);
        discardAllButton.disableProperty().bind(footerIdle);
        publishAllButton.disableProperty().bind(footerIdle);
        pathComboBox.disableProperty().bind(busy);

        setupPublishTo();

        Entity.provider().addSubscriberWithWeakReference(entityChangeSubscriber);
        eventBus.subscribe(FrameworkTopics.COMMIT_TOPIC, CommitEvent.class, commitSubscriber);
        refresh();
    }

    /** Stops following the store; called when the journal window shuts down. */
    public void shutdown() {
        Entity.provider().removeSubscriber(entityChangeSubscriber);
        eventBus.unsubscribe(FrameworkTopics.COMMIT_TOPIC, CommitEvent.class, commitSubscriber);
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
     * is written in, which the "Written in" line above it names ({@link #showModules}).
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
        modulesLabel.setTooltip(modulesTooltip);
        showModules(List.of());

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

    /**
     * Says in the "Written in" line where the listed changes are published: the name of the module
     * they are written in, or how many modules when they are in more than one, with each module and
     * its count of changes in the tooltip. With nothing listed the line is not shown.
     *
     * @param modules the modules the listed changes are written in
     */
    private void showModules(List<PublishStamps.Module> modules) {
        boolean any = !modules.isEmpty();
        modulesLine.setVisible(any);
        modulesLine.setManaged(any);
        modulesLabel.setText(PublishStamps.line(modules));
        modulesTooltip.setText(PublishStamps.detail(modules));
    }

    /** The modules the changes are written in, by name; read off the FX thread with the changes. */
    private List<PublishStamps.Module> writtenIn(List<UnpublishedChange> collected) {
        List<PublishStamps.Module> modules = new ArrayList<>();
        PublishStamps.modulesOf(collected.stream().map(UnpublishedChange::entity).toList()).forEach((module, changes) ->
                modules.add(new PublishStamps.Module(UnpublishedChange.text(module, "Unnamed", viewProperties.calculator()), changes)));
        modules.sort(Comparator.comparing(PublishStamps.Module::name, String.CASE_INSENSITIVE_ORDER));
        return modules;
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
            List<UnpublishedGroup> groups = UnpublishedGroup.groupsOf(collected, viewProperties.calculator());
            List<PublishStamps.Module> modules = writtenIn(collected);
            Platform.runLater(() -> {
                if (refreshes.accept(request)) {
                    show(collected, groups, modules);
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
     * version left the transaction (withdrawn, or published on its own) is not either.
     */
    private List<UnpublishedChange> collect() {
        Map<Long, UnpublishedChange> byNid = new LinkedHashMap<>();
        for (Transaction transaction : Transaction.activeTransactions()) {
            transaction.forEachComponentInTransaction(nid -> {
                if (byNid.containsKey(nid)) {
                    return;
                }
                Entity<?> entity = EntityHandle.get(nid).orNull();
                if (entity == null || entity instanceof StampEntity<?> || !entity.uncommitted()) {
                    return;
                }
                byNid.put(nid, UnpublishedChange.of(entity, viewProperties.calculator()));
            });
        }
        return new ArrayList<>(byNid.values());
    }

    private void show(List<UnpublishedChange> collected, List<UnpublishedGroup> groups, List<PublishStamps.Module> modules) {
        changes = collected;
        this.groups = groups;
        showModules(modules);
        List<TreeItem<UnpublishedRow>> items = new ArrayList<>();
        for (UnpublishedGroup group : groups) {
            TreeItem<UnpublishedRow> item = new RowItem(group);
            for (UnpublishedChange row : group.rows()) {
                item.getChildren().add(itemOf(row));
            }
            item.setExpanded(expandedGroups.contains(group.nid()));
            item.expandedProperty().subscribe(expanded -> {
                if (expanded) {
                    expandedGroups.add(group.nid());
                } else {
                    expandedGroups.remove(group.nid());
                }
            });
            items.add(item);
        }
        treeRoot.getChildren().setAll(items);
        changeCount.set(collected.size());
        groupCount.set(groups.size());
        followReview();
    }

    /** A row's tree item, with the changes nested under it; one with children remembers its fold. */
    private TreeItem<UnpublishedRow> itemOf(UnpublishedChange row) {
        TreeItem<UnpublishedRow> item = new RowItem(row);
        for (UnpublishedChange child : row.children()) {
            item.getChildren().add(itemOf(child));
        }
        if (!row.children().isEmpty()) {
            item.setExpanded(!foldedRows.contains(row.nid()));
            item.expandedProperty().subscribe(expanded -> {
                if (expanded) {
                    foldedRows.remove(row.nid());
                } else {
                    foldedRows.add(row.nid());
                }
            });
        }
        return item;
    }

    // ---- Review window ------------------------------------------------------------------------

    /**
     * Opens the review window, or fronts it, on the row's component: a group itself, or the
     * group a change is under.
     */
    private void review(UnpublishedRow row) {
        int index = switch (row) {
            case UnpublishedGroup group -> indexOfGroup(group.nid());
            case UnpublishedChange change -> indexOfGroupContaining(change.nid());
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
        UnpublishedGroup group = groups.get(index);
        int total = groups.size();
        int changeTotal = changes.size();
        reviewedNid = group.nid();
        reviewedIndex = index;
        ViewCalculator calculator = viewProperties.calculator();
        List<ChangeDiff> diffs = group.changes().stream().map(change -> ChangeDiff.of(change, calculator)).toList();
        String author = diffs.isEmpty() ? "" : calculator.getDescriptionTextOrNid(diffs.getFirst().after().authorNid());
        reviewWindow.show(new ChangeReviewKlWindow.Page(group, diffs, index, total, changeTotal, author));
        selectGroupRow(group.nid());
    }

    /**
     * Keeps the open review window on the rebuilt tree: the same component when it is still
     * listed (its changes may differ), else the one now at its place, or the last; nothing left
     * closes the window.
     */
    private void followReview() {
        if (reviewWindow == null) {
            return;
        }
        if (groups.isEmpty()) {
            closeReview();
            return;
        }
        int index = indexOfGroup(reviewedNid);
        showInReview(index < 0 ? Math.min(reviewedIndex, groups.size() - 1) : index);
    }

    private int indexOfGroup(long nid) {
        for (int i = 0; i < groups.size(); i++) {
            if (groups.get(i).nid() == nid) {
                return i;
            }
        }
        return -1;
    }

    /** The group listing the change with the nid, at any depth under its heading. */
    private int indexOfGroupContaining(long nid) {
        for (int i = 0; i < groups.size(); i++) {
            for (UnpublishedChange change : groups.get(i).changes()) {
                if (change.nid() == nid) {
                    return i;
                }
            }
        }
        return -1;
    }

    private void selectGroupRow(long nid) {
        for (TreeItem<UnpublishedRow> item : treeRoot.getChildren()) {
            if (item.getValue().nid() == nid) {
                changesTreeView.getSelectionModel().select(item);
                changesTreeView.scrollTo(changesTreeView.getRow(item));
                return;
            }
        }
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
            if (reviewedIndex < groups.size() - 1) {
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
        for (Transaction transaction : transactionsHoldingAnyOf(nidsOf(changes))) {
            if (!note.isEmpty()) {
                transaction.setTransactionName(note);
            }
            tasks.add(new CommitTransactionTask(transaction));
        }
        runTasks(tasks);
    }

    @FXML
    private void discardAll() {
        int count = changes.size();
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Discard " + count + (count == 1 ? " unpublished change" : " unpublished changes")
                        + "? The edits are lost and cannot be recovered.",
                ButtonType.CANCEL, ButtonType.OK);
        confirm.setTitle("Discard all changes");
        confirm.setHeaderText(null);
        confirm.initOwner(changesTreeView.getScene().getWindow());
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        List<Callable<?>> tasks = new ArrayList<>();
        for (Transaction transaction : transactionsHoldingAnyOf(nidsOf(changes))) {
            tasks.add(new CancelTransactionTask(transaction));
        }
        runTasks(tasks);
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
        Set<Long> selected = nidsOf(selection);
        Set<Long> others = nidsOf(changes);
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
        runTasks(tasks);
    }

    private void discard(Collection<UnpublishedChange> selection) {
        runTasks(createDiscardTasks(selection));
    }

    private void open(UnpublishedRow row) {
        EntityFacade component = switch (row) {
            case UnpublishedChange change -> change.entity();
            case UnpublishedGroup group -> group.component();
        };
        if (component == null) {
            return;
        }
        UnpublishedChange.Type type = switch (row) {
            case UnpublishedChange change -> change.type();
            case UnpublishedGroup group -> group.type();
        };
        switch (type) {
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
        EntityFacade component = switch (row) {
            case UnpublishedChange change -> change.entity();
            case UnpublishedGroup group -> group.component();
        };
        if (component == null) {
            return;
        }
        eventBus.publish(journalTopic, new MakeConceptWindowEvent(this,
                MakeConceptWindowEvent.OPEN_ENTITY_COMPONENT, component));
    }

    private static List<UnpublishedChange> changesOf(UnpublishedRow row) {
        return switch (row) {
            case UnpublishedChange change -> List.of(change);
            case UnpublishedGroup group -> group.changes();
        };
    }

    /***************************************************************************
     *                                                                         *
     * Supporting Classes                                                      *
     *                                                                         *
     **************************************************************************/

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
     * A tree row. A group: the component's badge, its kind tag (Edited when only semantics on
     * it changed), the count of semantic changes under it (none for a component changed on its
     * own), and the menu. A change: the badge over what the component is, the kind tag, and the
     * menu. The badge is a {@link KonceptBadge} named by the row's title: identicon, kind sigil
     * and name, so two components of one name are told apart by their identicons, and the row
     * drags, copies and pops out like a badge anywhere else. Every row keeps the fold gutter so
     * the badges of one level line up; a row with something under it shows the arrow.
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
        private KonceptBadge badge;
        private long badgeNid = Long.MIN_VALUE;
        private final Label subtitle = new Label();
        private final Label kindTag = new Label();
        private final Label count = new Label();
        private final Button menuButton = new Button();
        private final ContextMenu menu = new ContextMenu();
        private final MenuItem openItem = new MenuItem("Open");
        private final MenuItem publishItem = new MenuItem();
        private final MenuItem discardItem = new MenuItem();

        UnpublishedRowCell() {
            // A cell of no preferred width never widens the tree past its tray: the row takes the
            // tree's width and the labels ellipsize within it.
            setPrefWidth(0);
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

            Region kebab = new Region();
            kebab.getStyleClass().addAll("icon", "kebab-icon");
            menuButton.setGraphic(kebab);
            menuButton.getStyleClass().add("row-menu-button");
            menuButton.setFocusTraversable(false);
            menuButton.setOnAction(_ -> menu.show(menuButton, Side.BOTTOM, 0, 0));

            menu.getStyleClass().add("klcontext-menu");
            menu.getItems().addAll(openItem, new SeparatorMenuItem(), publishItem, discardItem);
            openItem.setOnAction(_ -> open(getItem()));
            publishItem.setOnAction(_ -> publish(changesOf(getItem())));
            discardItem.setOnAction(_ -> discard(changesOf(getItem())));

            row.getChildren().addAll(caretHitArea, text, kindTag, count, menuButton);
            row.setOnMouseClicked(event -> {
                if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2 && getItem() != null) {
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
            pseudoClassStateChanged(GROUP_ROW, !empty && item instanceof UnpublishedGroup);
            pseudoClassStateChanged(CHANGE_ROW, !empty && item instanceof UnpublishedChange);
            if (empty || item == null) {
                setGraphic(null);
                return;
            }
            // Every row keeps the gutter so the badges of a level line up; only one with something
            // to fold shows the arrow and takes clicks there.
            boolean folds = switch (item) {
                case UnpublishedGroup group -> !group.rows().isEmpty();
                case UnpublishedChange change -> !change.children().isEmpty();
            };
            caretHitArea.setVisible(folds);
            switch (item) {
                case UnpublishedGroup group -> {
                    showBadge(group.nid(), group.title(), group.untitled());
                    subtitle.setVisible(false);
                    subtitle.setManaged(false);
                    showTag(group.headingKind().label(), group.headingKind().name().toLowerCase());
                    int n = group.semanticChanges().size();
                    count.setText(Integer.toString(n));
                    // Every heading keeps the count's room so the tags line up; a zero is not shown.
                    count.setVisible(n > 0);
                    count.setManaged(true);
                    publishItem.setText("Publish this component");
                    discardItem.setText("Discard this component");
                }
                case UnpublishedChange change -> {
                    showBadge(change.nid(), change.title(), change.untitled());
                    subtitle.setText(change.subtitle());
                    subtitle.setVisible(change.showsSubtitle());
                    subtitle.setManaged(change.showsSubtitle());
                    // A subtitle dropped as a repeat takes its height with it; an untitled change
                    // keeps its two-line neighbours' height, centred.
                    text.getStyleClass().remove("one-line");
                    if (!change.untitled() && !change.showsSubtitle()) {
                        text.getStyleClass().add("one-line");
                    }
                    showTag(change.kind().label(), change.kind().name().toLowerCase());
                    count.setVisible(false);
                    count.setManaged(false);
                    publishItem.setText("Publish this change");
                    discardItem.setText("Discard this change");
                }
            }
            publishItem.setDisable(busy.get());
            discardItem.setDisable(busy.get());
            setGraphic(row);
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
