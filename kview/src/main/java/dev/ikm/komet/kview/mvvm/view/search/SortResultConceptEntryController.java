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

import static dev.ikm.komet.kview.mvvm.view.search.NextGenSearchController.getDragAndDropType;
import static dev.ikm.komet.kview.mvvm.view.search.NextGenSearchController.setUpDraggable;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.CURRENT_JOURNAL_WINDOW_TOPIC;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.VIEW_PROPERTIES;
import dev.ikm.komet.framework.Identicon;
import dev.ikm.komet.framework.search.HighlightedSegments;
import dev.ikm.komet.framework.view.ObservableViewNoOverride;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.events.MakeConceptWindowEvent;
import dev.ikm.komet.kview.events.MakeKLWindowEvent;
import dev.ikm.komet.kview.events.ShowNavigationalPanelEvent;
import dev.ikm.komet.kview.events.genediting.MakeGenEditingWindowEvent;
import dev.ikm.komet.kview.events.pattern.MakePatternWindowEvent;
import dev.ikm.komet.kview.mvvm.view.AbstractBasicController;
import dev.ikm.komet.layout.editor.StandardEditorWindows;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.coordinate.stamp.calculator.Latest;
import dev.ikm.tinkar.coordinate.stamp.calculator.LatestVersionSearchResult;
import dev.ikm.tinkar.entity.ConceptEntity;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.EntityVersion;
import dev.ikm.tinkar.entity.PatternEntity;
import dev.ikm.tinkar.entity.SemanticEntityVersion;
import dev.ikm.tinkar.events.EvtBus;
import dev.ikm.tinkar.events.EvtBusFactory;
import dev.ikm.tinkar.common.service.RemoteConceptSearchService;
import dev.ikm.tinkar.common.service.ServiceLifecycleManager;
import dev.ikm.tinkar.terms.EntityFacade;
import javafx.application.Platform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.text.TextFlow;
import org.carlfx.cognitive.loader.InjectViewModel;
import org.carlfx.cognitive.viewmodel.SimpleViewModel;
import org.carlfx.cognitive.viewmodel.ViewModel;

import java.util.List;
import java.util.UUID;

public class SortResultConceptEntryController extends AbstractBasicController {

    private static final Logger LOG = LoggerFactory.getLogger(SortResultConceptEntryController.class);
    private static final int LIST_VIEW_CELL_SIZE = 40;

    /** What the card keeps for itself beside its text: the identicon, the gaps and the paddings. */
    private static final double TEXT_WIDTH_INSET = 79;

    @FXML
    private Pane searchEntryContainer;

    @FXML
    private ImageView identicon;

    @FXML
    private TextFlow componentTextFlow;

    @FXML
    private HBox retiredHBox;

    @FXML
    private Label retiredLabel;

    @FXML
    private ListView<DescriptionSemanticRow> descriptionsListView;

    @FXML
    private Node dragIndicator;

    private boolean retired;

    private EvtBus eventBus;

    private Entity<EntityVersion> entity;

    /** Public UUIDs carried from a remote search result when no local entity is available. */
    private List<UUID> remotePublicIds;

    private ObservableViewNoOverride windowView;

    @InjectViewModel
    private SimpleViewModel searchEntryViewModel;

    @FXML
    public void initialize() {
        eventBus = EvtBusFactory.getDefaultEvtBus();
        dragIndicator.setVisible(false);
        searchEntryContainer.setOnMouseEntered(mouseEvent -> dragIndicator.setVisible(entity instanceof ConceptEntity));
        searchEntryContainer.setOnMouseExited(mouseEvent -> dragIndicator.setVisible(false));

        // The card is as wide as the results list, and its text takes what the card leaves it: 253 of the
        // card's 332 before the tray is resized. The row's height is worked out from this width.
        searchEntryContainer.widthProperty().subscribe(() -> componentTextFlow.setPrefWidth(
                Math.max(0, searchEntryContainer.getWidth() - TEXT_WIDTH_INSET)));

        searchEntryContainer.setOnMouseClicked(mouseEvent -> {
            // double left click opens the KL-driven general-purpose window; alt + double left
            // click opens the classic window instead
            if (mouseEvent.getButton().equals(MouseButton.PRIMARY)) {
                if (mouseEvent.getClickCount() == 2) {
                    if (entity instanceof ConceptEntity conceptEntity) {
                        if (mouseEvent.isAltDown()) {
                            eventBus.publish(searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC), new MakeConceptWindowEvent(this, MakeConceptWindowEvent.OPEN_CONCEPT_FROM_CONCEPT,
                                    conceptEntity));
                        } else {
                            eventBus.publish(searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC), new MakeKLWindowEvent(this, MakeKLWindowEvent.OPEN_STANDARD_WINDOW,
                                    conceptEntity, StandardEditorWindows.CONCEPT_WINDOW));
                        }
                    } else if (entity instanceof PatternEntity patternEntity) {
                        if (mouseEvent.isAltDown()) {
                            eventBus.publish(searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC), new MakePatternWindowEvent(this, MakePatternWindowEvent.OPEN_PATTERN, patternEntity, getViewProperties()));
                        } else {
                            eventBus.publish(searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC), new MakeKLWindowEvent(this, MakeKLWindowEvent.OPEN_STANDARD_WINDOW,
                                    patternEntity, StandardEditorWindows.PATTERN_WINDOW));
                        }
                    } else if (remotePublicIds != null && !remotePublicIds.isEmpty()) {
                        // Remote-backed result: fetch the concept from the server first, then open
                        // the same windows a local result does — Concept (2), or classic with alt.
                        boolean classic = mouseEvent.isAltDown();
                        withConcept(conceptEntity -> eventBus.publish(
                                searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC),
                                classic
                                        ? new MakeConceptWindowEvent(this, MakeConceptWindowEvent.OPEN_CONCEPT_FROM_CONCEPT, conceptEntity)
                                        : new MakeKLWindowEvent(this, MakeKLWindowEvent.OPEN_STANDARD_WINDOW,
                                                conceptEntity, StandardEditorWindows.CONCEPT_WINDOW)));
                    }
                }
            }
        });

        descriptionsListView.setFixedCellSize(LIST_VIEW_CELL_SIZE);
        descriptionsListView.getItems().addListener((ListChangeListener<? super DescriptionSemanticRow>) change -> updateListViewPrefHeight());
        updateListViewPrefHeight();

        descriptionsListView.setCellFactory(param -> new DescriptionSemanticListCell());
    }

    public void populateConcept(ActionEvent actionEvent) {
        withConcept(conceptEntity -> eventBus.publish(searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC),
                new MakeConceptWindowEvent(this, MakeConceptWindowEvent.OPEN_CONCEPT_FROM_CONCEPT, conceptEntity)));
    }

    public void openInConceptNavigator(ActionEvent actionEvent) {
        withConcept(conceptEntity -> eventBus.publish(searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC),
                new ShowNavigationalPanelEvent(this, ShowNavigationalPanelEvent.SHOW_CONCEPT_NAVIGATIONAL_FROM_CONCEPT, conceptEntity)));
    }

    public void openAsKLWindow(ActionEvent actionEvent, String windowTitle) {
        UUID journalTopic = searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC);
        if (entity == null) {
            withConcept(conceptEntity -> eventBus.publish(journalTopic,
                    new MakeKLWindowEvent(this, MakeKLWindowEvent.OPEN_ENTITY_FROM_ENTITY, conceptEntity, windowTitle)));
            return;
        }
        eventBus.publish(journalTopic,
                new MakeKLWindowEvent(this, MakeKLWindowEvent.OPEN_ENTITY_FROM_ENTITY, entity, windowTitle));
    }

    /**
     * Runs {@code action} with this result's concept on the UI thread.
     *
     * <p>A local result has its entity already. A result from a remote search (Komet connected over
     * gRPC) carries only the concept's UUIDs, so the concept is fetched from the server into the
     * local store first — every action on the row works the same either way, where before only a
     * double-click fetched it and the menu actions silently did nothing. The fetched concept is kept,
     * so later actions on the same row do not fetch again.
     */
    private void withConcept(java.util.function.Consumer<ConceptEntity> action) {
        if (entity instanceof ConceptEntity conceptEntity) {
            action.accept(conceptEntity);
            return;
        }
        if (remotePublicIds == null || remotePublicIds.isEmpty()) {
            return;
        }
        List<UUID> ids = List.copyOf(remotePublicIds);
        Thread.ofVirtual().start(() -> {
            try {
                RemoteConceptSearchService remote = ServiceLifecycleManager.get()
                        .getRunningService(RemoteConceptSearchService.class)
                        .orElseThrow(() -> new IllegalStateException("RemoteConceptSearchService not available"));
                long nid = remote.loadConceptWithSemantics(ids);
                Entity<?> loaded = EntityHandle.get(nid).orNull();
                if (loaded instanceof ConceptEntity loadedConcept) {
                    Platform.runLater(() -> {
                        entity = loadedConcept;
                        action.accept(loadedConcept);
                    });
                } else {
                    LOG.warn("Loaded entity for {} is not a ConceptEntity: {}", ids, loaded);
                }
            } catch (Exception ex) {
                LOG.warn("Failed to load concept details from remote backend for {}: {}", ids, ex.getMessage());
            }
        });
    }

    public boolean isRetired() {
        return retired;
    }

    public void setRetired(boolean retired) {
        this.retired = retired;
    }

    public HBox getRetiredHBox() {
        return this.retiredHBox;
    }

    public Label getRetiredLabel() {
        return this.retiredLabel;
    }

    public void setIdenticon(Image identiconImage) {
        this.identicon.setImage(identiconImage);
    }

    /**
     * Render the concept's title into the cell header. The input may be a
     * Lucene-formatted highlighted snippet from
     * {@link dev.ikm.tinkar.coordinate.stamp.calculator.StampCalculator#highlight(String, String)}
     * — words wrapped in {@code <B>...</B>} get the {@code highlight} CSS class
     * on their containing {@code StackPane}, matching the per-word visual
     * treatment of the description-semantic rows below the header.
     *
     * @param highlightedTopText the marked-up title (or plain text if no terms
     *                           matched, or null/empty)
     */
    public void setComponentText(String highlightedTopText) {
        HighlightedSegments.renderHighlightedInto(componentTextFlow, highlightedTopText);
    }

    public ObservableList<DescriptionSemanticRow> getDescriptionListViewItems() { return descriptionsListView.getItems(); }

    /**
     * One row of the expanded description-semantics list.
     *
     * <p>{@code publicIds} is populated only for rows from a remote search service, whose
     * {@code result} carries an absent {@link Latest} because there is no local entity
     * behind it. It is the row's only identity in that case; locally sourced rows leave it
     * empty and resolve identity from the result's own version.
     *
     * @param result    the search result backing this row
     * @param publicIds UUIDs of the matched semantic, for remote rows
     */
    public record DescriptionSemanticRow(LatestVersionSearchResult result, List<UUID> publicIds) {
        public DescriptionSemanticRow(LatestVersionSearchResult result) {
            this(result, List.of());
        }
    }

    @Override
    public void updateView() {
    }

    @Override
    public void clearView() {
    }

    @Override
    public void cleanup() {
    }

    public void setData(Entity<EntityVersion> entity) {
        this.entity = entity;
    }

    /**
     * Sets the public UUIDs from a remote search result. Used when no local entity is
     * available so that double-click can fetch the full concept from the remote backend.
     */
    public void setRemotePublicIds(List<UUID> publicIds) {
        this.remotePublicIds = publicIds;
    }

    public void setWindowView(ObservableViewNoOverride windowView) {
        this.windowView = windowView;
    }

    @Override
    public ViewProperties getViewProperties() {
        return searchEntryViewModel.getPropertyValue(VIEW_PROPERTIES);
    }

    @Override
    public <T extends ViewModel> T getViewModel() {
        return null;
    }

    private void updateListViewPrefHeight() {
        int itemsNumber = descriptionsListView.getItems().size();
        /* adding a number to LIST_VIEW_CELL_SIZE to account for padding, etc */
        double newPrefHeight = itemsNumber * (LIST_VIEW_CELL_SIZE + 3);
        double maxHeight = descriptionsListView.getMaxHeight();

        descriptionsListView.setPrefHeight(Math.min(newPrefHeight, maxHeight));
    }

    /***************************************************************************
     *                                                                         *
     * Support Classes                                                         *
     *                                                                         *
     **************************************************************************/

    class DescriptionSemanticListCell extends ListCell<DescriptionSemanticRow> {
        private HBox cellContainer = new HBox();
        private TextFlow textFlow = new TextFlow();
        private ImageView identicon = new ImageView();
        private long currentNid = -1;

        @SuppressWarnings("removal")
        public DescriptionSemanticListCell() {
            cellContainer.getChildren().addAll(
                    identicon,
                    textFlow
            );

            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);

            identicon.setFitHeight(16);
            identicon.setFitWidth(16);

            cellContainer.setOnMouseClicked(mouseEvent -> {
                if (currentNid == -1) {
                    return;
                }

                if (mouseEvent.getButton().equals(MouseButton.PRIMARY)) {
                    if (mouseEvent.getClickCount() == 2) {
                        EntityFacade semanticChronology = EntityHandle.get(currentNid).expectEntity();
                        // alt + double click opens the classic Semantic window instead
                        if (mouseEvent.isAltDown()) {
                            EvtBusFactory.getDefaultEvtBus().publish(searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC),
                                    new MakeConceptWindowEvent(this,
                                            MakeConceptWindowEvent.OPEN_ENTITY_COMPONENT, semanticChronology));
                            return;
                        }
                        EvtBusFactory.getDefaultEvtBus().publish(searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC),
                                new MakeGenEditingWindowEvent(this,
                                        MakeGenEditingWindowEvent.OPEN_GEN_EDIT, semanticChronology, searchEntryViewModel.getPropertyValue(VIEW_PROPERTIES)));
                    }
                }
            });

            cellContainer.getStyleClass().add("cell-container");
            textFlow.getStyleClass().add("text-container");
        }

        @Override
        protected void updateItem(DescriptionSemanticRow item, boolean empty) {
            if (item == null || empty) {
                setGraphic(null);
                identicon.setImage(null);
                currentNid = -1;
            } else {
                // Reset first: cells are recycled, and a remote row resolves neither the
                // image nor the nid, so a stale one would otherwise show the previous
                // row's icon and open the previous row's semantic on double-click.
                identicon.setImage(null);
                currentNid = -1;

                LatestVersionSearchResult result = item.result();
                if (result.latestVersion() != null && result.latestVersion().isPresent()) {
                    SemanticEntityVersion semanticEntityVersion = result.latestVersion().get();
                    identicon.setImage(Identicon.generateIdenticonImage(semanticEntityVersion.publicId()));
                    currentNid = semanticEntityVersion.nid();
                    setUpDraggable(cellContainer, semanticEntityVersion.entity(), getDragAndDropType(semanticEntityVersion.entity()));
                } else if (!item.publicIds().isEmpty()) {
                    // Remote row: no local entity, so the public ID sent with the match is
                    // the only identity available. Enough to draw the icon; opening and
                    // dragging still need a real entity and stay disabled.
                    identicon.setImage(Identicon.generateIdenticonImage(
                            PublicIds.of(item.publicIds().toArray(new UUID[0]))));
                }
                HighlightedSegments.renderHighlightedInto(textFlow, result.highlightedString());
                setGraphic(cellContainer);
            }
        }
    }
}
