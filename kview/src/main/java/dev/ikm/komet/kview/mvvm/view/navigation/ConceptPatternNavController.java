package dev.ikm.komet.kview.mvvm.view.navigation;

import dev.ikm.komet.framework.controls.KonceptKindResolver;
import dev.ikm.komet.framework.dnd.KometClipboard;
import dev.ikm.komet.framework.dnd.KonceptDragGlyph;
import dev.ikm.komet.framework.settings.KonceptGlyphSettings;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.controls.ComponentSearchTextField;
import dev.ikm.komet.kview.controls.ConceptMatchList;
import dev.ikm.komet.kview.controls.ConceptNavigatorTreeItem;
import dev.ikm.komet.kview.controls.ConceptNavigatorUtils;
import dev.ikm.komet.kview.controls.InvertedTree;
import dev.ikm.komet.kview.controls.KLComponentControlFactory;
import dev.ikm.komet.kview.controls.KLConceptNavigatorControl;
import dev.ikm.komet.kview.controls.KLConceptSearchControl;
import dev.ikm.komet.kview.controls.SingleSelectionContextMenu;
import dev.ikm.komet.kview.controls.Toast;
import dev.ikm.komet.kview.events.pattern.PatternSavedEvent;
import dev.ikm.komet.kview.mvvm.model.DragAndDropInfo;
import dev.ikm.komet.kview.mvvm.model.DragAndDropType;
import dev.ikm.komet.kview.mvvm.view.journal.JournalController;
import dev.ikm.komet.kview.mvvm.view.search.BackgroundSearch;
import dev.ikm.komet.kview.mvvm.viewmodel.PatternNavViewModel;
import dev.ikm.komet.layout.editor.StandardEditorWindows;
import dev.ikm.komet.navigator.graph.Navigator;
import dev.ikm.komet.navigator.graph.ViewNavigator;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.TinkExecutor;
import dev.ikm.tinkar.coordinate.stamp.calculator.LatestVersionSearchResult;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.EntityService;
import dev.ikm.tinkar.events.EvtBusFactory;
import dev.ikm.tinkar.events.Subscriber;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.EntityFacade;

import org.carlfx.cognitive.loader.Config;
import org.carlfx.cognitive.loader.FXMLMvvmLoader;
import org.carlfx.cognitive.loader.InjectViewModel;
import org.carlfx.cognitive.loader.JFXNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javafx.application.Platform;
import javafx.beans.property.Property;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.TreeItem;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static dev.ikm.komet.kview.mvvm.viewmodel.PatternNavViewModel.PATTERN_COLLECTION;
import static dev.ikm.komet.kview.events.EventTopics.SAVE_PATTERN_TOPIC;
import static dev.ikm.komet.kview.mvvm.model.DragAndDropType.PATTERN;
import static dev.ikm.komet.kview.mvvm.view.navigation.PatternNavEntryController.PatternNavEntry.INSTANCES;
import static dev.ikm.komet.kview.mvvm.view.navigation.PatternNavEntryController.PatternNavEntry.PATTERN_FACADE;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.CURRENT_JOURNAL_WINDOW_TOPIC;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.VIEW_PROPERTIES;

public class ConceptPatternNavController {
    private static final Logger LOG = LoggerFactory.getLogger(ConceptPatternNavController.class);

    public static final String PATTERN_NAV_ENTRY_FXML = "pattern-nav-entry.fxml";

    private static final int maxChildrenInPatternViewer = 150;

    @FXML
    private ToggleGroup conPatToggleGroup;

    @FXML
    private ToggleButton conceptsToggleButton;

    @FXML
    private ToggleButton patternsToggleButton;

    @FXML
    private BorderPane navContentPane;

    private ScrollPane patternNavigationPane;

    private VBox patternsVBox;

    /** The PATTERNS side: the reference-component search text field over the scrolling pattern list. */
    private VBox patternsPanel;

    /** Narrows every pattern's SEMANTIC ELEMENTS to the instances referencing the chosen component. */
    private ComponentSearchTextField referenceComponentSearch;

    /** A pattern's row in the list and the controller behind it. */
    private record PatternRow(HBox node, PatternNavEntryController controller) {
    }

    /** The pattern rows in their loaded (name) order. */
    private final List<PatternRow> patternRows = new ArrayList<>();


    private Pane conceptNavigator;

    @FXML
    private ScrollPane scrollPane;

    @FXML
    private VBox scrollPaneContent;

    @InjectViewModel
    private PatternNavViewModel patternNavViewModel;

    private JournalController journalController;

    private Subscriber<PatternSavedEvent> patternCreationEventSubscriber;

    private KLConceptNavigatorControl conceptNavigatorControl;

    public ConceptPatternNavController(JournalController journalController) {
        this.journalController = journalController;
    }

    @FXML
    public void initialize() {
        patternNavigationPane = new ScrollPane();
        patternNavigationPane.setFitToWidth(true);
        patternNavigationPane.getStyleClass().add("pattern-navigation-scroll-pane");

        patternsVBox = new VBox();
        patternsVBox.getStyleClass().add("pattern-navigation-container");

        patternNavigationPane.setContent(patternsVBox);

        patternsVBox.getChildren().clear();

        // default to classic concept navigation
        conceptsToggleButton.setSelected(true);

        conceptNavigator = loadConceptNavigatorPanel();

        // set the Pattern ScrollPane preferred width so the toggle button's
        // panel won't change widths when button selected

        Platform.runLater(() -> {
            patternNavigationPane.setPrefWidth(conceptNavigator.getWidth());
        });

        navContentPane.setCenter(conceptNavigator);

        // set up listeners when the toggle button changes
        conPatToggleGroup.selectedToggleProperty().subscribe((oldVal, newVal) -> {
            // if they click the same toggle twice, we can just ignore it
            if (newVal == null) {
                if (oldVal.equals(conceptsToggleButton)) {
                    showConcepts();
                } else if (oldVal.equals(patternsToggleButton)) {
                    showPatterns();
                }
                return;
            }
            if (newVal.equals(conceptsToggleButton)) {
                showConcepts();
            } else {
                showPatterns();
            }
        });

        // Refresh the patterns and semantics TODO: FIXME Primitive Data has caches that don't refresh. See reload() method.
        patternCreationEventSubscriber = _ -> {
            LOG.info("A New Pattern has been added/created. Reloading all the Patterns.");
            patternsVBox.getChildren().clear();
            patternRows.clear();
            patternNavViewModel.reload();
        };
        EvtBusFactory.getDefaultEvtBus().subscribe(SAVE_PATTERN_TOPIC, PatternSavedEvent.class, patternCreationEventSubscriber);

        ViewProperties viewProperties = patternNavViewModel.getPropertyValue(VIEW_PROPERTIES);

        // The reference-component search over the pattern list (the KL Pattern window's instances
        // search, browser-wide): choosing a component narrows every pattern's SEMANTIC ELEMENTS to
        // the instances referencing it, and only components some pattern references are suggested.
        referenceComponentSearch = KLComponentControlFactory.createComponentSearchTextField(viewProperties.calculator());
        referenceComponentSearch.setPromptText("Search instances by component");
        referenceComponentSearch.setSuggestionFilter(this::isReferencedByAnyPattern);
        referenceComponentSearch.searchedComponentProperty().subscribe(this::applyReferenceComponentFilter);

        patternsPanel = createPatternsPanel(referenceComponentSearch, patternNavigationPane);

        // callback when all patterns are loaded. For each build up children instances.
        patternNavViewModel.setOnReload(stream -> {
            stream.forEach(patternItem -> {
                long patternNid = patternItem.nid();
                // load the pattern instances into an observable list
                ObservableList<Object> patternChildren = FXCollections.observableArrayList();
                // populate the collection of instance for each pattern: read only the semantics
                // shown, and count the rest without reading them (on SNOMED CT, millions)
                int childCount = EntityService.get().countSemanticsOfPattern(patternNid);
                EntityService.get().semanticsOfPattern(patternNid, 0, maxChildrenInPatternViewer - 1)
                        .forEach(semantic -> patternChildren.add(semantic.nid()));

                if (childCount >= maxChildrenInPatternViewer) {
                    NumberFormat numberFormat = NumberFormat.getInstance();
                    patternChildren.add(numberFormat.format(childCount - maxChildrenInPatternViewer) + " additional semantics suppressed...");
                }

                Platform.runLater(() -> {
                    // load the pattern entry FXML and controller
                    Config patternInstanceConfig = new Config()
                            .fxml(PatternNavEntryController.class.getResource(PATTERN_NAV_ENTRY_FXML))
                            .updateViewModel("instancesViewModel", viewModel ->
                                    viewModel.addProperty(VIEW_PROPERTIES, viewProperties)
                                            .addProperty(CURRENT_JOURNAL_WINDOW_TOPIC, (Property) patternNavViewModel.getProperty(CURRENT_JOURNAL_WINDOW_TOPIC))
                                            .addProperty(PATTERN_FACADE, patternItem)
                                            .addProperty(INSTANCES, patternChildren, true)
                            );

                    JFXNode<Pane, PatternNavEntryController> patternNavEntryJFXNode = FXMLMvvmLoader.make(patternInstanceConfig);

                    HBox patternHBox = (HBox) patternNavEntryJFXNode.node();
                    patternHBox.getStyleClass().add("pattern-instance-container");

                    setUpDraggable(patternHBox, patternItem, PATTERN);

                    patternsVBox.getChildren().add(patternHBox);

                    PatternRow row = new PatternRow(patternHBox, patternNavEntryJFXNode.controller());
                    patternRows.add(row);
                    // A search already chosen applies to a row loaded after it.
                    EntityFacade searched = referenceComponentSearch.getSearchedComponent();
                    if (searched != null) {
                        row.controller().setReferenceComponentFilter(searched);
                        orderRowsByMatch();
                    }
                });
            });
        });


        // initial loading of the patterns.
        patternNavViewModel.reload();
    }

    /**
     * Creates the Nextgen ConceptNavigator tree view
     */
    private Pane loadConceptNavigatorPanel() {
        ViewProperties viewProperties = patternNavViewModel.getPropertyValue(VIEW_PROPERTIES);
        Navigator navigator = new ViewNavigator(viewProperties.nodeView());
        KLConceptSearchControl searchControl = new KLConceptSearchControl();
        searchControl.setContainer(scrollPaneContent);
        searchControl.setViewProperties(viewProperties);
        searchControl.setNavigator(navigator);
        ConceptFilterController conceptFilterController = new ConceptFilterController();
        searchControl.setOnAction(_ -> {
            String query = searchControl.getText();
            searchControl.setActiveSearchQuery(query);
            ViewCalculator calculator = viewProperties.calculator();
            searchControl.setResultsPlaceholder("Searching..."); // DUMMY, resources?
            // The navigator the tree shows: under a Show filter it gives parents only to the concepts
            // the tree keeps, so a concept the filter hides is not offered as a result.
            Navigator shownNavigator = conceptNavigatorControl.getNavigator();
            TinkExecutor.threadPool().execute(() -> {
                try {
                    List<LatestVersionSearchResult> results = calculator.search(query, 1000).toList();
                    results.sort((o1, o2) -> Float.compare(o2.score(), o1.score()));
                    Map<Long, List<LatestVersionSearchResult>> topNidMatchMap = new LinkedHashMap<>();
                    results.forEach(result -> topNidMatchMap.computeIfAbsent(result.latestVersion().get()
                            .chronology().topEnclosingComponentNid(), _ -> new ArrayList<>()).add(result));
                    Map<KLConceptSearchControl.SearchResult, List<LatestVersionSearchResult>> searchResultsMap = new LinkedHashMap<>();
                    topNidMatchMap.keySet().forEach(key ->
                            navigator.getViewCalculator().latest(key).ifPresent(_ -> {
                                // Add one search result per parent, ignoring concepts or patterns that don't have a parent
                                for (long parentNid : shownNavigator.getParentNids(key)) {
                                    searchResultsMap.put(new KLConceptSearchControl.SearchResult(ConceptFacade.make(parentNid),
                                            ConceptFacade.make(key)), topNidMatchMap.get(key));
                                }
                            }));
                    searchResultsMap.forEach((_, v) -> v.sort((o1, o2) -> Float.compare(o2.score(), o1.score())));

                    List<Map.Entry<KLConceptSearchControl.SearchResult, List<LatestVersionSearchResult>>> entries =
                            new ArrayList<>(searchResultsMap.entrySet());
                    entries.sort((m1, m2) -> Float.compare(m2.getValue().getFirst().score(), m1.getValue().getFirst().score()));
                    // ignore map.Entry::values for now (a list of description semantics)
                    List<KLConceptSearchControl.SearchResult> searchResults = entries.stream().map(Map.Entry::getKey).toList();

                    Platform.runLater(() -> {
                        // Under a Show filter, finding nothing may be the filter's doing: the box says so.
                        searchControl.setResultsPlaceholder(conceptFilterController.getSearchNoResultsText());
                        searchControl.resultsProperty().addAll(searchResults);
                    });

                } catch (Exception e) {
                    String failure = BackgroundSearch.report(query, e);
                    Platform.runLater(() -> searchControl.setResultsPlaceholder(failure));
                }
            });
        });

        searchControl.setOnFilterAction(_ -> {
            // TODO
        });

        conceptNavigatorControl = new KLConceptNavigatorControl();
        // The tree shows the Show filter's navigator: the view's own while no filter is set, a
        // narrowed one while one is. The search box says so while it searches a narrowed tree.
        conceptFilterController.navigatorProperty().subscribe(conceptNavigatorControl::setNavigator);
        conceptFilterController.setBaseNavigator(navigator);
        searchControl.promptTextProperty().bind(conceptFilterController.searchPromptProperty());
        conceptNavigatorControl.setShowTags(false);
        // The row of the concept in the journal's focused window shows its identicon in full colour.
        conceptNavigatorControl.activeComponentProperty().bind(journalController.focusedWindowComponentProperty());
        // With the Show row's Follow window switch on, the tree also goes to that row.
        conceptNavigatorControl.followActiveComponentProperty()
                .bind(conceptFilterController.getBar().followWindowProperty());
        // The defined dot, the alternate-parents tree and the identicons follow the app-wide glyph
        // settings while the navigator is showing.
        ObservableValue<Boolean> navigatorOnScene = KonceptGlyphSettings.liveFor(conceptNavigatorControl);
        conceptNavigatorControl.showDefinitionStatusProperty()
                .bind(KonceptGlyphSettings.showDefinitionStatus().when(navigatorOnScene));
        conceptNavigatorControl.showMultipleParentsProperty()
                .bind(KonceptGlyphSettings.showMultipleParents().when(navigatorOnScene));
        conceptNavigatorControl.showIdenticonsProperty()
                .bind(KonceptGlyphSettings.showSidePanelIdenticons().when(navigatorOnScene));
        conceptNavigatorControl.setOnAction(action -> switch (action) {
            // single selection
            case OPEN_IN_WORKSPACE -> this::openInWorkspace;
            case SHOW_RELATED_CONCEPTS -> {
                // Dummy, for now just add the parents of the selected item as related content:
                TreeItem<ConceptFacade> selectedItem = conceptNavigatorControl.getSelectionModel().getSelectedItem();
                if (selectedItem != null) {
                    conceptNavigatorControl.getNavigator().getParentNids(selectedItem.getValue().nid());
                    List<ConceptFacade> list = Arrays.stream(conceptNavigatorControl.getNavigator().getParentNids(selectedItem.getValue().nid())).boxed()
                            .map(nid -> (ConceptFacade) EntityHandle.get(nid).expectConcept()).toList();
                    ((ConceptNavigatorTreeItem) selectedItem).setRelatedConcepts(list);
                }
                yield i -> LOG.info("Click on {}", i.description());
            }
            // multiple selection
            case POPULATE_SELECTION -> this::openInWorkspace;
            case SEND_TO_JOURNAL, SEND_TO_CHAPTER, COPY, SAVE_TO_FAVORITES -> _ -> {}; // TODO: Add implementation
        });
        conceptNavigatorControl.setOnKLAction((conceptFacade, windowTitle) -> {
            journalController.newCreateGenPurposeKLWindow(conceptFacade, windowTitle);
        });
        conceptNavigatorControl.setOnKLDynamicCardAction((conceptFacade, windowTitle) -> {
            journalController.newCreateDynamicComponentCardWindow(conceptFacade, windowTitle);
        });
        conceptNavigatorControl.setOnKLConceptWindowAction(conceptFacade ->
                journalController.newCreateStandardKLWindow(conceptFacade, StandardEditorWindows.CONCEPT_WINDOW));
        conceptNavigatorControl.setOnClassicConceptWindowAction(journalController::createConceptWindow);
        conceptNavigatorControl.setOnConceptNavigationFailed((conceptFacade, message) -> {
            Toast toast = JournalController.toast();
            if (toast != null) {
                toast.show(Toast.Status.FAILURE, message);
            } else {
                LOG.warn("Concept could not be displayed in the navigator: {}", message);
            }
        });

        // Under a Show filter the row's Tree | List switch swaps the tree for the flat list of the
        // matching concepts. A search does to the list what it does to the tree: it takes no row
        // away, and its results point at rows and go to them.
        ConceptMatchList matchList = conceptFilterController.getMatchList();

        // A search result points at a concept where it is shown: its row in the list while the
        // list stands in for the tree, else its place in the tree. A result the list does not have
        // is a parent the tree keeps for context, so the tree comes back for it.
        searchControl.setOnLongHover(conceptItem -> {
            if (conceptFilterController.isListShown() && matchList.highlightMatch(conceptItem.childNid())) {
                return;
            }
            conceptFilterController.showTree();
            conceptNavigatorControl.expandAndHighlightConcept(conceptItem);
        });
        // A click on a result selects its concept: its row in the list, or in the tree under the
        // parent the result names. Either takes the focus from the search box: the tree shows its
        // selection only while it has it.
        searchControl.setOnSearchResultClick(conceptItem -> {
            if (conceptFilterController.isListShown() && matchList.selectMatch(conceptItem.childNid())) {
                return;
            }
            conceptFilterController.showTree();
            conceptNavigatorControl.expandAndSelectConcept(conceptItem);
            conceptNavigatorControl.requestFocus();
        });
        searchControl.setOnClearSearch(_ -> {
            ConceptNavigatorUtils.resetConceptNavigator(conceptNavigatorControl);
            matchList.clearHighlight();
        });

        matchList.visibleProperty().bind(conceptFilterController.listShownProperty());
        matchList.managedProperty().bind(matchList.visibleProperty());
        conceptNavigatorControl.visibleProperty().bind(conceptFilterController.listShownProperty().not());
        conceptNavigatorControl.managedProperty().bind(conceptNavigatorControl.visibleProperty());
        conceptFilterController.setOnShowInTree(this::showConcept);

        // A row of the list acts as a row of the tree does: the same windows on a double click, the
        // same drag, the same menu.
        matchList.setOnOpen(match ->
                journalController.newCreateStandardKLWindow(conceptOf(match), StandardEditorWindows.CONCEPT_WINDOW));
        matchList.setOnOpenAlternative(match -> journalController.createConceptWindow(conceptOf(match)));
        matchList.setOnDragStarted((match, dragboard) -> ConceptNavigatorUtils.putConceptOnDragboard(dragboard,
                conceptOf(match), match.name(), conceptNavigatorControl.getNavigator().getViewCalculator()));
        matchList.setContextMenuProvider(this::contextMenuOf);

        VBox nodePanel = new VBox(searchControl, conceptFilterController.getBar(), conceptNavigatorControl, matchList,
                conceptFilterController.getLegend());
        nodePanel.getStyleClass().add("concept-navigator-container");
        VBox.setVgrow(conceptNavigatorControl, Priority.ALWAYS);
        VBox.setVgrow(matchList, Priority.ALWAYS);

        // When nodeView changes, update the Navigator, to update the Search Control and the FilterOptionsPopup, and
        // also rebuild the ConceptNavigator treeView
        viewProperties.nodeView().subscribe((_, nv) -> {
            ViewNavigator nav = new ViewNavigator(nv);
            searchControl.setNavigator(nav);
            conceptFilterController.setBaseNavigator(nav);
        });

        return nodePanel;
    }

    /**
     * Opens a concept in the standard KL Concept window, from the "Open in Workspace" and
     * "Populate Selection" menu items. Deferred until the menu has closed: a window
     * built and attached in the same frame can corrupt the app's looked-up colours (IKE-Network/ike-komet-wsr#4).
     */
    private void openInWorkspace(ConceptFacade concept) {
        Platform.runLater(() ->
                journalController.newCreateStandardKLWindow(concept, StandardEditorWindows.CONCEPT_WINDOW));
    }

    private static ConceptFacade conceptOf(ConceptMatchList.Match match) {
        return EntityHandle.get(match.nid()).expectConcept();
    }

    /**
     * The menu of a row of the list of matching concepts: the one a row of the tree has, with the
     * same actions. Made anew each time, as it lists the windows of the KL editor of the moment.
     */
    private ContextMenu contextMenuOf(ConceptMatchList.Match match) {
        ConceptFacade concept = conceptOf(match);
        SingleSelectionContextMenu menu = new SingleSelectionContextMenu();
        // As in the tree, the related concepts are the parents for now, and choosing one does nothing yet.
        menu.setRelatedByMenuItemAction(
                Arrays.stream(conceptNavigatorControl.getNavigator().getParentNids(match.nid())).boxed()
                        .map(nid -> (ConceptFacade) EntityHandle.get(nid).expectConcept()).toList(),
                related -> LOG.info("Click on {}", related.description()));
        menu.setWorkspaceMenuItemAction(_ -> openInWorkspace(concept));
        menu.setKLWindowMenuItemAction(windowTitle -> journalController.newCreateGenPurposeKLWindow(concept, windowTitle));
        menu.setKLDynamicCardMenuItemAction(windowTitle ->
                journalController.newCreateDynamicComponentCardWindow(concept, windowTitle));
        return menu;
    }

    @FXML
    private void showConcepts() {
        navContentPane.setCenter(conceptNavigator);
        conceptsToggleButton.setSelected(true);
    }

    @FXML
    private void showPatterns() {
        navContentPane.setCenter(patternsPanel);
        patternsToggleButton.setSelected(true);
    }

    private void setUpDraggable(Node node, EntityFacade entity, DragAndDropType dropType) {
        Objects.requireNonNull(node, "The node must not be null.");
        Objects.requireNonNull(entity, "The entity must not be null.");

        // Associate the node with the entity's public ID and type for later retrieval or identification
        node.setUserData(new DragAndDropInfo(dropType, entity.publicId()));

        // Set up the drag detection event handler
        node.setOnDragDetected(mouseEvent -> {
            // Initiate a drag-and-drop gesture with copy or move transfer mode
            Dragboard dragboard = node.startDragAndDrop(TransferMode.COPY_OR_MOVE);

            // Create the content to be placed on the dragboard
            // Here, KometClipboard is used to encapsulate the entity's unique identifier (nid)
            KometClipboard content = new KometClipboard(EntityFacade.make(entity.nid()));

            // The canonical GENERATED glyph, not a snapshot of this row (ikmdev/komet#882).
            // Snapshotting dragged the row's own border and geometry, rescaled to the standard
            // height — soft and off-magnification — and could never carry a kind sigil, so a
            // pattern dragged without its P. Resolving from the nid supplies the sigil
            // (ikmdev/komet#883); a null calculator is enough, since a pattern's kind follows
            // from the entity type.
            KonceptDragGlyph.setDragView(dragboard,
                    KonceptKindResolver.resolve(entity.nid(), null),
                    entity.publicId(), PrimitiveData.text(entity.nid()), false);

            // Place the content on the dragboard
            dragboard.setContent(content);

            // Log the drag event details for debugging or auditing
            LOG.info("Drag detected on node: " + mouseEvent.toString());

            // Consume the mouse event to prevent further processing
            mouseEvent.consume();
        });
    }

    /**
     * Assembles the PATTERNS side: the search text field in its own row over the scrolling pattern list.
     * The list asks for more height than the column has, and a VBox short of room shrinks every
     * child towards its minimum; the search text field keeps its minimum at its preferred height, so the
     * scroll pane takes the whole shortfall.
     *
     * @param searchTextField   the reference-component search text field
     * @param patternList the scroll pane holding the pattern rows
     */
    public static VBox createPatternsPanel(Node searchTextField, ScrollPane patternList) {
        StackPane searchContainer = new StackPane(searchTextField);
        searchContainer.getStyleClass().add("pattern-navigation-search");
        VBox panel = new VBox(searchContainer, patternList);
        panel.getStyleClass().add("pattern-browser");
        VBox.setVgrow(patternList, Priority.ALWAYS);
        return panel;
    }

    /**
     * Applies the browser-wide reference-component search to every pattern row: each narrows its
     * SEMANTIC ELEMENTS to the instances referencing the component, and the rows with matches move
     * ahead of those without. A null component lifts it, restoring the name order.
     */
    private void applyReferenceComponentFilter(EntityFacade component) {
        patternRows.forEach(row -> row.controller().setReferenceComponentFilter(component));
        if (component == null) {
            patternsVBox.getChildren().setAll(patternRows.stream().map(PatternRow::node).toList());
        } else {
            orderRowsByMatch();
        }
    }

    /** Rows with matches first, each group in name order. */
    private void orderRowsByMatch() {
        patternsVBox.getChildren().setAll(patternRows.stream()
                .sorted(Comparator.comparing(row -> !row.controller().hasFilterMatches()))
                .map(PatternRow::node)
                .toList());
    }

    /**
     * Whether some pattern has an instance referencing the component. Runs on the search text field's
     * thread, so it reads a copy of the pattern list the FX thread fills.
     */
    private boolean isReferencedByAnyPattern(EntityFacade component) {
        List<EntityFacade> patterns = List.copyOf(patternNavViewModel.getObservableList(PATTERN_COLLECTION));
        return patterns.stream().anyMatch(pattern ->
                EntityService.get().semanticsForComponentOfPattern(component.nid(), pattern.nid()).findAny().isPresent());
    }

    public void toggleConcepts() {
        conceptsToggleButton.setSelected(true);
    }

    public void showConcept(final long conceptNid) {
        if (conceptNavigatorControl == null) {
            LOG.error("Concept navigator control is null");
            return;
        }
        conceptNavigatorControl.expandAndSelectConcept(new InvertedTree.ConceptItem(-1, conceptNid, ""));
    }

    /**
     * Stops following application-wide events: the event bus outlives the journal this panel is on, and the
     * subscription holds the panel and, through it, the journal. Called when the journal shuts down.
     */
    public void shutdown() {
        if (patternCreationEventSubscriber != null) {
            EvtBusFactory.getDefaultEvtBus().unsubscribe(SAVE_PATTERN_TOPIC, PatternSavedEvent.class,
                    patternCreationEventSubscriber);
        }
    }
}