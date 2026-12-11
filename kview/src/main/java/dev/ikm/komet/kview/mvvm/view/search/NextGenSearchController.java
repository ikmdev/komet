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
package dev.ikm.komet.kview.mvvm.view.search;

import static dev.ikm.komet.kview.mvvm.model.DragAndDropType.CONCEPT;
import static dev.ikm.komet.kview.mvvm.model.DragAndDropType.PATTERN;
import static dev.ikm.komet.kview.mvvm.model.DragAndDropType.SEMANTIC;
import static dev.ikm.komet.kview.mvvm.model.DragAndDropType.STAMP;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.CURRENT_JOURNAL_WINDOW_TOPIC;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.VIEW_PROPERTIES;
import dev.ikm.komet.framework.dnd.KometClipboard;
import dev.ikm.komet.framework.dnd.KonceptDragGlyph;
import dev.ikm.komet.framework.dnd.KonceptDragSource;
import dev.ikm.tinkar.coordinate.Calculators;
import dev.ikm.komet.framework.search.HighlightedSegments;
import dev.ikm.komet.framework.search.IdentifierQuery;
import dev.ikm.komet.framework.search.SearchPanelController;
import dev.ikm.tinkar.common.service.RemoteConceptSearchService;
import dev.ikm.tinkar.common.service.ServiceLifecycleManager;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.controls.AutoCompleteTextField;
import dev.ikm.komet.layout.controls.FilterOptionsPopup;
import dev.ikm.komet.kview.controls.GraphFilterOptionsNavigator;
import dev.ikm.komet.kview.mvvm.model.DragAndDropInfo;
import dev.ikm.komet.kview.mvvm.model.DragAndDropType;
import dev.ikm.komet.kview.mvvm.viewmodel.NextGenSearchViewModel;
import dev.ikm.komet.navigator.graph.Navigator;
import dev.ikm.komet.navigator.graph.ViewNavigator;
import dev.ikm.tinkar.common.util.text.NaturalOrder;
import dev.ikm.tinkar.coordinate.stamp.calculator.Latest;
import dev.ikm.tinkar.coordinate.stamp.calculator.LatestVersionSearchResult;
import dev.ikm.tinkar.entity.ConceptEntity;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityVersion;
import dev.ikm.tinkar.entity.PatternEntity;
import dev.ikm.tinkar.entity.SemanticEntity;
import dev.ikm.tinkar.entity.SemanticEntityVersion;
import dev.ikm.tinkar.entity.StampEntity;
import dev.ikm.tinkar.terms.EntityFacade;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuButton;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.input.Dragboard;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.util.Callback;
import org.carlfx.cognitive.loader.InjectViewModel;
import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.MutableList;
import org.eclipse.collections.api.map.primitive.MutableLongObjectMap;
import org.eclipse.collections.impl.factory.primitive.LongObjectMaps;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;


public class NextGenSearchController {

    private static final Logger LOG = LoggerFactory.getLogger(NextGenSearchController.class);

    public static final int MAX_RESULT_SIZE = 1000;

    private static final PseudoClass FILTER_SET = PseudoClass.getPseudoClass("filter-set");
    private static final PseudoClass FILTER_SHOWING = PseudoClass.getPseudoClass("filter-showing");

    /** On the results list while it is empty: it keeps the tray's white instead of the cards' wash. */
    private static final PseudoClass NO_RESULTS = PseudoClass.getPseudoClass("no-results");

    @FXML
    private Pane root;

    @FXML
    private ListView searchResultsListView;

    /** The pill that names the sort in use and opens the menu of the four sorts. */
    @FXML
    private MenuButton sortByButton;

    /** How many results the list holds, at the right end of the sort row. */
    @FXML
    private Label resultCountLabel;

    @FXML
    private StackPane filterPane;

    @FXML
    private AutoCompleteTextField<EntityFacade> searchField;

    /** What the results list says while it is empty: a hint before a search, the miss after one. */
    private final Label placeholderLabel = new Label();

    /** The sort the results are listed in; the pill's menu changes it. */
    private RemoteConceptSearchService.SortOption sortOption = RemoteConceptSearchService.SortOption.TOP_COMPONENT;

    private FilterOptionsPopup filterOptionsPopup;

    private SearchResultType currentSearchResultType;

    /**
     * The text of the most recent text query, captured by {@link #doSearch} so
     * that cells reused by the {@link ListView}'s virtual flow can highlight
     * the concept title against the still-current query — set
     * {@code TOP_COMPONENT} cells receive a {@code Supplier<String>} of this
     * field, not a one-shot copy. Empty when no text query is active (e.g.
     * after an NID/UUID lookup).
     */
    private volatile String currentQueryText = "";

    @InjectViewModel
    private NextGenSearchViewModel nextGenSearchViewModel;

    public void initialize() {
        placeholderLabel.getStyleClass().add("search-placeholder");
        searchResultsListView.setPlaceholder(placeholderLabel);
        searchResultsListView.getItems().subscribe(this::updateResultCount);
        updateResultCount();

        clearView();
        updatePlaceholder();
        setUpSortMenu();

        setCurrentSearchResultType(SearchResultType.TOP_COMPONENT);

        filterOptionsPopup = new FilterOptionsPopup(FilterOptionsPopup.FILTER_TYPE.SEARCH, getViewProperties().parentView());

        // listen to changes to the current overrideable view, after changes coming from the parentView
        // or the FilterOptionsPopup, updating the Navigator, and triggering the search
        getViewProperties().nodeView().subscribe((_, nv) -> {
            filterOptionsPopup.setNavigator(new GraphFilterOptionsNavigator(new ViewNavigator(nv)));
            doSearch(new ActionEvent(null, null));
        });

        // Subscribe default F.O. to this nodeView, so changes from its menu are propagated to default F.O.
        // Typically, changes to nodeView can come from parentView, if the coordinate has no overrides
        filterOptionsPopup.getFilterOptionsUtils().subscribeFilterOptionsToView(
                filterOptionsPopup.getInheritedFilterOptions(), getViewProperties().nodeView());

        // Subscribe nodeView to F.O., so changes from the F.O. popup are propagated to this nodeView
        filterOptionsPopup.filterOptionsProperty().subscribe((oldFilterOptions, filterOptions) -> {
            if (oldFilterOptions != null) {
                filterOptionsPopup.getFilterOptionsUtils().unsubscribeNodeFilterOptions();
            }
            if (filterOptions != null) {
                filterOptionsPopup.getFilterOptionsUtils().subscribeViewToFilterOptions(filterOptions, getViewProperties().nodeView());
            }
        });

        root.heightProperty().subscribe(h -> filterOptionsPopup.setStyle("-popup-pref-height: " + h));
        filterPane.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (filterOptionsPopup.getNavigator() == null) {
                Navigator navigator = new ViewNavigator(getViewProperties().nodeView());
                filterOptionsPopup.setNavigator(new GraphFilterOptionsNavigator(navigator));
            }
            if (e.getButton() == MouseButton.PRIMARY) {
                if (filterOptionsPopup.isShowing()) {
                    e.consume();
                    filterOptionsPopup.hide();
                } else {
                    Bounds bounds = root.localToScreen(root.getLayoutBounds());
                    filterOptionsPopup.show(root.getScene().getWindow(), bounds.getMaxX(), bounds.getMinY());
                }
            }
        });
        filterOptionsPopup.showingProperty().subscribe(showing ->
                filterPane.pseudoClassStateChanged(FILTER_SHOWING, showing));

        filterOptionsPopup.defaultOptionsSetProperty().subscribe(isDefault ->
                filterPane.pseudoClassStateChanged(FILTER_SET, !isDefault));
    }

    /** Fills the sort pill's menu with the four sorts, the one in use ticked. */
    private void setUpSortMenu() {
        ToggleGroup sortGroup = new ToggleGroup();
        for (RemoteConceptSearchService.SortOption option : RemoteConceptSearchService.SortOption.values()) {
            RadioMenuItem item = new RadioMenuItem(sortLabel(option));
            item.setMnemonicParsing(false);
            item.setToggleGroup(sortGroup);
            item.setSelected(option == sortOption);
            item.setOnAction(_ -> setSortOption(option));
            sortByButton.getItems().add(item);
        }
        sortByButton.setText(sortLabel(sortOption));
    }

    private static String sortLabel(RemoteConceptSearchService.SortOption option) {
        return switch (option) {
            case TOP_COMPONENT -> "Top component";
            case TOP_COMPONENT_ALPHA -> "Top component (alphabetical)";
            case SEMANTIC -> "Matched description";
            case SEMANTIC_ALPHA -> "Matched description (alphabetical)";
        };
    }

    /** Takes the sort chosen in the pill's menu and lists the current query's results in it. */
    private void setSortOption(RemoteConceptSearchService.SortOption option) {
        sortOption = option;
        sortByButton.setText(sortLabel(option));
        setCurrentSearchResultType(switch (option) {
            case TOP_COMPONENT, TOP_COMPONENT_ALPHA -> SearchResultType.TOP_COMPONENT;
            case SEMANTIC, SEMANTIC_ALPHA -> SearchResultType.DESCRIPTION_SEMANTICS;
        });
        if (!searchField.getText().isBlank()) {
            doSearch(new ActionEvent(null, null));
        }
    }

    private void updateResultCount() {
        int count = searchResultsListView.getItems().size();
        resultCountLabel.setText(count == 0 ? "" : count == 1 ? "1 result" : count + " results");
        searchResultsListView.pseudoClassStateChanged(NO_RESULTS, count == 0);
    }

    private void updatePlaceholder() {
        placeholderLabel.setText(currentQueryText.isEmpty()
                ? "Type a name or an identifier and press Enter."
                : "No results for “" + currentQueryText + "”.");
    }

    private void setCurrentSearchResultType(SearchResultType newSearchResultType) {
        if (newSearchResultType == currentSearchResultType) {
            return;
        }

        searchResultsListView.getItems().clear();

        switch (newSearchResultType) {
            case TOP_COMPONENT ->
                searchResultsListView.setCellFactory((Callback<ListView<Map.Entry<SearchPanelController.NidTextRecord, List<LatestVersionSearchResult>>>, ListCell<Map.Entry<SearchPanelController.NidTextRecord, List<LatestVersionSearchResult>>>>) param ->
                        new SearchCellTopComponent(getViewProperties(), getJournalTopic(), getViewProperties().parentView(), () -> currentQueryText)
                );
            case DESCRIPTION_SEMANTICS ->
                searchResultsListView.setCellFactory((Callback<ListView<LatestVersionSearchResult>, ListCell<LatestVersionSearchResult>>) param ->
                        new SearchCellDescriptionSemantic(getViewProperties(), getJournalTopic(), getViewProperties().parentView()));
            case NID ->
                searchResultsListView.setCellFactory((Callback<ListView<Integer>, ListCell<Integer>>) param ->
                        new SearchCellNid(getViewProperties(),  getJournalTopic(), getViewProperties().parentView()));
        }

        currentSearchResultType = newSearchResultType;
    }


    @FXML
    private void doSearch(ActionEvent actionEvent) {
        clearView();
        String queryText = searchField.getText().strip();
        currentQueryText = queryText;
        updatePlaceholder();
        Optional<RemoteConceptSearchService> remoteSearch =
                ServiceLifecycleManager.get().getRunningService(RemoteConceptSearchService.class);
        try {
            // A query that names components by identifier — a nid, a UUID, or a bracketed list
            // of either — is answered with those components. Anything else is a text search.
            Optional<IdentifierQuery> identifierQuery = IdentifierQuery.parse(queryText);
            if (identifierQuery.isPresent()) {
                for (long nid : identifierQuery.get().nids()) {
                    addComponentFromNid(nid);
                }
            } else if (remoteSearch.isPresent()) {
                RemoteConceptSearchService remote = remoteSearch.get();
                final String remoteQuery = queryText;
                boolean isSemanticMode = sortOption == RemoteConceptSearchService.SortOption.SEMANTIC
                        || sortOption == RemoteConceptSearchService.SortOption.SEMANTIC_ALPHA;
                if (isSemanticMode) {
                    setCurrentSearchResultType(SearchResultType.DESCRIPTION_SEMANTICS);
                    List<RemoteConceptSearchService.SemanticResult> results =
                            remote.searchFlat(remoteQuery, MAX_RESULT_SIZE, sortOption);
                    LOG.info("{} remote flat results returned for query: {} sortBy: {}", results.size(), remoteQuery, sortOption);
                    List<LatestVersionSearchResult> converted = results.stream()
                            .map(r -> new LatestVersionSearchResult(
                                    new Latest<>(SemanticEntityVersion.class),
                                    0,
                                    r.score(),
                                    r.highlightedText()))
                            .toList();
                    searchResultsListView.getItems().setAll(converted);
                } else {
                    setCurrentSearchResultType(SearchResultType.TOP_COMPONENT);
                    List<RemoteConceptSearchService.GroupedResult> results =
                            remote.searchGrouped(remoteQuery, MAX_RESULT_SIZE, sortOption);
                    LOG.info("{} remote grouped results returned for query: {} sortBy: {}", results.size(), remoteQuery, sortOption);
                    List<Map.Entry<SearchPanelController.NidTextRecord, List<LatestVersionSearchResult>>> entries =
                            results.stream().map(g -> {
                                List<UUID> uuids = g.publicId().stream().map(UUID::fromString).toList();
                                // Nid 0 because nids are local to a data store and mean nothing
                                // here; the cell renders from the public IDs instead. That also
                                // means it cannot look the label up locally, so use the name the
                                // service resolved -- displayName() prefers the highlighted
                                // preferred name, matching what the local branch shows.
                                // Positionally aligned with the semantics list built below,
                                // so the cell can pair each row with its own identity.
                                List<List<UUID>> semanticUuids = g.matchingSemantics().stream()
                                        .map(m -> m.publicId().stream().map(UUID::fromString).toList())
                                        .toList();
                                SearchPanelController.NidTextRecord key =
                                        new SearchPanelController.NidTextRecord(
                                                0, g.displayName(), g.active(), uuids, semanticUuids);
                                List<LatestVersionSearchResult> semantics = g.matchingSemantics().stream()
                                        .map(m -> new LatestVersionSearchResult(
                                                new Latest<>(SemanticEntityVersion.class),
                                                0,
                                                m.score(),
                                                m.highlightedText()))
                                        .toList();
                                return Map.entry(key, semantics);
                            }).toList();
                    searchResultsListView.getItems().setAll(entries);
                }
            } else {
                List<LatestVersionSearchResult> results = getViewProperties().calculator().search(queryText, MAX_RESULT_SIZE).toList();
                LOG.info("{} search results returned for query: {}", results.size(), queryText);

                List processedResults;
                switch (sortOption) {
                    case TOP_COMPONENT -> {
                        setCurrentSearchResultType(SearchResultType.TOP_COMPONENT);

                        // used a linked hash map to maintain insertion order
                        LinkedHashMap<SearchPanelController.NidTextRecord, List<LatestVersionSearchResult>> topItems = new LinkedHashMap<>();

                        // sort by top component score order
                        results.sort((o1, o2) -> Float.compare(o2.score(), o1.score()));

                        createMapOfEntries(topItems, results);

                        // sort children inside each by score
                        topItems.forEach((k, v) -> v.sort((o1, o2) ->
                                Float.compare(o2.score(), o1.score())));

                        List<Map.Entry<SearchPanelController.NidTextRecord, List<LatestVersionSearchResult>>> myList = new ArrayList<>(topItems.entrySet());

                        myList.sort((m1, m2) ->
                                Float.compare(m2.getValue().getFirst().score(), m1.getValue().getFirst().score()));

                        processedResults = myList;
                    }
                    case TOP_COMPONENT_ALPHA -> {
                        setCurrentSearchResultType(SearchResultType.TOP_COMPONENT);

                        // sort by natural order
                        results.sort((o1, o2) -> NaturalOrder.compareStrings(o1.latestVersion().get().fieldValues().get(o1.fieldIndex()).toString(),
                                o2.latestVersion().get().fieldValues().get(o2.fieldIndex()).toString()));

                        Map<SearchPanelController.NidTextRecord, List<LatestVersionSearchResult>> topItems = new HashMap<>();
                        // create the sort order for the topItems map collection
                        topItems = new TreeMap<>((o1, o2) -> NaturalOrder.compareStrings(o1.text(), o2.text()));

                        createMapOfEntries(topItems, results);

                        List<Map.Entry<SearchPanelController.NidTextRecord, List<LatestVersionSearchResult>>> myList = new ArrayList<>(topItems.entrySet());

                        // sort the children
                        myList.forEach(m -> Collections.sort(m.getValue(), (e1, e2) ->
                                NaturalOrder.compareStrings(formatHighlightedString(e1.highlightedString()), formatHighlightedString(e2.highlightedString()))
                        ));

                        processedResults = myList;
                    }
                    case SEMANTIC -> {
                        setCurrentSearchResultType(SearchResultType.DESCRIPTION_SEMANTICS);

                        results.sort((o1, o2) -> Float.compare(o2.score(), o1.score()));

                        processedResults = results;
                    }
                    case SEMANTIC_ALPHA -> {
                        setCurrentSearchResultType(SearchResultType.DESCRIPTION_SEMANTICS);

                        results.sort((o1, o2) -> NaturalOrder.compareStrings(formatHighlightedString(o1.highlightedString()),
                                formatHighlightedString(o2.highlightedString())));

                        processedResults = results;
                    }
                    default -> throw new IllegalStateException("Unexpected sort option: " + sortOption);
                }

                searchResultsListView.getItems().setAll(processedResults);
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void addComponentFromNid(long nid) {
        setCurrentSearchResultType(SearchResultType.NID);

        searchResultsListView.getItems().add(nid);
    }

    static DragAndDropType getDragAndDropType(Entity entity) {
        return switch (entity){
            case ConceptEntity conceptEntity -> CONCEPT;
            case SemanticEntity semanticEntity -> SEMANTIC;
            case PatternEntity patternEntity -> PATTERN;
            case StampEntity stampEntity -> STAMP;
            default -> throw new IllegalStateException("Unexpected value: " + entity);
        };
    }

    /**
     * Configures the specified {@link Node} to support drag-and-drop operations associated with the given {@link Entity}.
     * <p>     * When a drag is detected on the node, this method initializes a dragboard with the entity's identifier and
     * sets a custom drag image for visual feedback.
     *
     * @param node   the JavaFX {@link Node} to be made draggable
     * @param entity the {@link Entity} associated with the node, providing data for the drag operation
     * @throws NullPointerException if either {@code node} or {@code entity} is {@code null}
     */
    static void setUpDraggable(Node node, Entity<?> entity, DragAndDropType dropType) {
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

            // A concept result drags as the canonical koncept pill, built from its identity, so it
            // matches the same concept dragged anywhere else (ike-issues#854); a semantic or pattern
            // result keeps the node snapshot.
            if (dropType == DragAndDropType.CONCEPT) {
                // Resolve name (fully-qualified first) and inactive through the default view — the
                // same overload the navigators use — so the glyph is identical from every source.
                KonceptDragGlyph.setDragView(dragboard, entity.nid(), Calculators.View.Default());
            } else {
                KonceptDragSource.setDragView(dragboard, node);
            }

            // Place the content on the dragboard
            dragboard.setContent(content);

            // Log the drag event details for debugging or auditing
            LOG.info("Drag detected on node: " + mouseEvent.toString());

            // Consume the mouse event to prevent further processing
            mouseEvent.consume();
        });
    }

    private void createMapOfEntries(Map<SearchPanelController.NidTextRecord, List<LatestVersionSearchResult>> topItems,
                                    List<LatestVersionSearchResult> results) {
        MutableLongObjectMap<MutableList<LatestVersionSearchResult>> topNidMatchMap = LongObjectMaps.mutable.empty();
        for (LatestVersionSearchResult result : results) {
            topNidMatchMap.getIfAbsentPut(result.latestVersion().get().chronology().topEnclosingComponentNid(),
                    () -> Lists.mutable.empty()).add(result);
        }
        // topItems is similar to tempRoot
        for (long topNid : topNidMatchMap.keySet().toArray()) {
            String topText = getViewProperties().nodeView().calculator().getFullyQualifiedDescriptionTextWithFallbackOrNid(topNid);
            Latest<EntityVersion> latestTopVersion = getViewProperties().nodeView().calculator().latest(topNid);
            latestTopVersion.ifPresent(entityVersion -> {
                topItems.put(new SearchPanelController.NidTextRecord(topNid, topText, entityVersion.active()),
                        topNidMatchMap.get(topNid));
            });
        }
    }

    private ViewProperties getViewProperties() {
        return nextGenSearchViewModel.getPropertyValue(VIEW_PROPERTIES);
    }

    private UUID getJournalTopic() {
        return nextGenSearchViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC);
    }

    private String formatHighlightedString(String highlightedString) {
        return HighlightedSegments.stripMarkup(highlightedString).replaceAll("\\s+", " ");
    }



    public void clearView() {
        searchResultsListView.getItems().clear();
    }


    /***************************************************************************
     *                                                                         *
     * Support Classes                                                         *
     *                                                                         *
     **************************************************************************/

    private enum SearchResultType {
        TOP_COMPONENT,
        DESCRIPTION_SEMANTICS,
        NID
    }
}

