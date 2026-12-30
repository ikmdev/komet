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
import dev.ikm.tinkar.terms.EntityFacade;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TitledPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextFlow;
import org.carlfx.cognitive.loader.InjectViewModel;
import org.carlfx.cognitive.viewmodel.SimpleViewModel;
import org.carlfx.cognitive.viewmodel.ViewModel;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public class SortResultConceptEntryController extends AbstractBasicController {

    private static final Logger LOG = LoggerFactory.getLogger(SortResultConceptEntryController.class);

    /** What the card keeps for itself beside its text: the identicon, the drag grip, the gaps and the paddings. */
    private static final double TEXT_WIDTH_INSET = 70;

    /** The gap between the name and the Retired chip, as the stylesheet spaces the header. */
    private static final double HEADER_SPACING = 10;

    /**
     * What stands between the card's edges and the text of a matched description in the well: the
     * card's and the well's borders and paddings, and the row's own border, padding, identicon and gap.
     */
    private static final double DESCRIPTION_TEXT_WIDTH_INSET = 78;

    @FXML
    private Pane searchEntryContainer;

    @FXML
    private ImageView identicon;

    @FXML
    private TextFlow componentTextFlow;

    @FXML
    private Label retiredLabel;

    /** The well of matched semantics; its title is the well's header and says how many matched. */
    @FXML
    private TitledPane descriptionsTitledPane;

    /** The well's rows, one per matched semantic; filled while the well is open. */
    @FXML
    private VBox descriptionsBox;

    private final ObservableList<DescriptionSemanticRow> matchedDescriptions = FXCollections.observableArrayList();

    @FXML
    private Node dragIndicator;

    private boolean retired;

    private EvtBus eventBus;

    private Entity<?> entity;

    /** Public UUIDs carried from a remote search result when no local entity is available. */
    private List<UUID> remotePublicIds;

    private RemoteEntities remoteEntities = RemoteEntities.FROM_SERVER;

    private ObservableViewNoOverride windowView;

    @InjectViewModel
    private SimpleViewModel searchEntryViewModel;

    @FXML
    public void initialize() {
        eventBus = EvtBusFactory.getDefaultEvtBus();
        dragIndicator.setVisible(false);
        searchEntryContainer.setOnMouseEntered(mouseEvent -> dragIndicator.setVisible(entity instanceof ConceptEntity));
        searchEntryContainer.setOnMouseExited(mouseEvent -> dragIndicator.setVisible(false));

        // The card is as wide as the results list, and its text takes what the card leaves it.
        // The row's height is worked out from this width.
        searchEntryContainer.widthProperty().subscribe(this::updateTextWidth);
        setRetired(false);

        searchEntryContainer.setOnMouseClicked(mouseEvent -> {
            // double left click opens the KL-driven general-purpose window; alt + double left
            // click opens the classic window instead
            if (mouseEvent.getButton().equals(MouseButton.PRIMARY)) {
                if (mouseEvent.getClickCount() == 2) {
                    // A remote result's component is fetched from the server first, then opened in the
                    // same windows as a local one.
                    boolean classic = mouseEvent.isAltDown();
                    withEntity(opened -> openWindow(opened, classic));
                }
            }
        });

        matchedDescriptions.subscribe(this::updateDescriptionsWell);
        descriptionsTitledPane.expandedProperty().subscribe(this::updateDescriptionsWell);
        updateDescriptionsWell();
    }

    /** Opens a concept or a pattern in the general-purpose window, or in the classic one. */
    private void openWindow(Entity<?> opened, boolean classic) {
        UUID journalTopic = searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC);
        switch (opened) {
            case ConceptEntity<?> concept when classic -> eventBus.publish(journalTopic,
                    new MakeConceptWindowEvent(this, MakeConceptWindowEvent.OPEN_CONCEPT_FROM_CONCEPT, concept));
            case ConceptEntity<?> concept -> eventBus.publish(journalTopic,
                    new MakeKLWindowEvent(this, MakeKLWindowEvent.OPEN_STANDARD_WINDOW, concept, StandardEditorWindows.CONCEPT_WINDOW));
            case PatternEntity<?> pattern when classic -> eventBus.publish(journalTopic,
                    new MakePatternWindowEvent(this, MakePatternWindowEvent.OPEN_PATTERN, pattern, getViewProperties()));
            case PatternEntity<?> pattern -> eventBus.publish(journalTopic,
                    new MakeKLWindowEvent(this, MakeKLWindowEvent.OPEN_STANDARD_WINDOW, pattern, StandardEditorWindows.PATTERN_WINDOW));
            default -> LOG.warn("No window opens for a search result that is neither a concept nor a pattern: {}", opened.publicId());
        }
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
        withEntity(opened -> eventBus.publish(journalTopic,
                new MakeKLWindowEvent(this, MakeKLWindowEvent.OPEN_ENTITY_FROM_ENTITY, opened, windowTitle)));
    }

    /** Runs {@code action} with this result's concept on the UI thread; nothing for a pattern. */
    private void withConcept(Consumer<ConceptEntity<?>> action) {
        withEntity(opened -> {
            if (opened instanceof ConceptEntity<?> concept) {
                action.accept(concept);
            }
        });
    }

    /**
     * Runs {@code action} with this result's concept or pattern on the UI thread.
     *
     * <p>A local result has its entity already. A result from a remote search (Komet connected over
     * gRPC) carries only the component's UUIDs, so it is fetched from the server into the local store
     * first, and every action on the row works the same either way. The fetched entity is kept, so
     * later actions on the same row do not fetch again.
     */
    private void withEntity(Consumer<Entity<?>> action) {
        if (entity != null) {
            action.accept(entity);
            return;
        }
        List<UUID> ids = remotePublicIds;
        if (ids == null || ids.isEmpty()) {
            return;
        }
        remoteEntities.load(ids, loaded -> {
            // The list reuses its cards: this one may show another result by now.
            if (remotePublicIds == ids) {
                entity = loaded;
            }
            action.accept(loaded);
        });
    }

    public boolean isRetired() {
        return retired;
    }

    /**
     * Says whether this result's component is retired. A retired one shows the Retired chip after
     * its name, and the name gives the chip its room.
     */
    public void setRetired(boolean retired) {
        this.retired = retired;
        retiredLabel.setVisible(retired);
        retiredLabel.setManaged(retired);
        updateTextWidth();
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

    /** The semantics that matched the search under this result's component, in the order the well lists them. */
    public ObservableList<DescriptionSemanticRow> getMatchedDescriptions() { return matchedDescriptions; }

    /**
     * One row of the well of matched semantics.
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
     * available so that double-click can fetch the full component from the remote backend.
     */
    public void setRemotePublicIds(List<UUID> publicIds) {
        this.remotePublicIds = publicIds;
    }

    /** Sets where a remote result's component is loaded from, in place of the server Komet is connected to. */
    public void setRemoteEntities(RemoteEntities remoteEntities) {
        this.remoteEntities = remoteEntities;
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

    /**
     * The name takes the card's width less the card's own insets and, when it shows, the Retired chip;
     * a matched description takes what the well and its row leave it. Each wraps at that width, and the
     * card's height follows.
     */
    private void updateTextWidth() {
        double chipWidth = retired ? retiredLabel.prefWidth(-1) + HEADER_SPACING : 0;
        componentTextFlow.setPrefWidth(Math.max(0, searchEntryContainer.getWidth() - TEXT_WIDTH_INSET - chipWidth));

        double descriptionTextWidth = Math.max(0, searchEntryContainer.getWidth() - DESCRIPTION_TEXT_WIDTH_INSET);
        for (Node row : descriptionsBox.getChildren()) {
            ((DescriptionSemanticRowView) row).setTextWidth(descriptionTextWidth);
        }
    }

    /**
     * The well's header says how many semantics matched. Its rows are only there while it is open:
     * the results list reuses its cards as it scrolls, and most of them stay closed.
     */
    private void updateDescriptionsWell() {
        int count = matchedDescriptions.size();
        descriptionsTitledPane.setText(count == 1
                ? "1 matching description"
                : count + " matching descriptions");

        if (descriptionsTitledPane.isExpanded()) {
            descriptionsBox.getChildren().setAll(matchedDescriptions.stream()
                    .map(row -> (Node) new DescriptionSemanticRowView(row))
                    .toList());
            updateTextWidth();
        } else {
            descriptionsBox.getChildren().clear();
        }
    }

    /***************************************************************************
     *                                                                         *
     * Support Classes                                                         *
     *                                                                         *
     **************************************************************************/

    /**
     * A matched semantic in the well: a small card with the semantic's identicon and its text, the
     * matched words marked. The text wraps, so a long description makes a taller row.
     */
    private class DescriptionSemanticRowView extends HBox {

        private final TextFlow textFlow = new TextFlow();

        DescriptionSemanticRowView(DescriptionSemanticRow row) {
            ImageView identicon = new ImageView();
            identicon.setFitHeight(16);
            identicon.setFitWidth(16);

            getStyleClass().add("cell-container");
            textFlow.getStyleClass().add("text-container");
            HBox.setHgrow(textFlow, Priority.ALWAYS);
            // the identicon stands beside the first line of a text that wraps
            StackPane identiconContainer = new StackPane(identicon);
            identiconContainer.getStyleClass().add("identicon-container");
            getChildren().addAll(identiconContainer, textFlow);

            LatestVersionSearchResult result = row.result();
            HighlightedSegments.renderHighlightedInto(textFlow, result.highlightedString());

            if (result.latestVersion() != null && result.latestVersion().isPresent()) {
                SemanticEntityVersion semanticEntityVersion = result.latestVersion().get();
                identicon.setImage(Identicon.generateIdenticonImage(semanticEntityVersion.publicId()));
                setUpDraggable(this, semanticEntityVersion.entity(), getDragAndDropType(semanticEntityVersion.entity()));
                setOnMouseClicked(mouseEvent -> {
                    if (mouseEvent.getButton() == MouseButton.PRIMARY && mouseEvent.getClickCount() == 2) {
                        openSemantic(semanticEntityVersion.nid(), mouseEvent.isAltDown());
                    }
                });
            } else if (!row.publicIds().isEmpty()) {
                // Remote row: no local entity, so the public ID sent with the match is
                // the only identity available. Enough to draw the icon; opening and
                // dragging need a real entity, so this row offers neither.
                identicon.setImage(Identicon.generateIdenticonImage(
                        PublicIds.of(row.publicIds().toArray(new UUID[0]))));
            }
        }

        void setTextWidth(double width) {
            textFlow.setPrefWidth(width);
        }

        /** Opens the semantic in the general-purpose editing window; with alt held, in the classic one. */
        private void openSemantic(long nid, boolean classicWindow) {
            EntityFacade semanticChronology = EntityHandle.get(nid).expectEntity();
            if (classicWindow) {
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
}
