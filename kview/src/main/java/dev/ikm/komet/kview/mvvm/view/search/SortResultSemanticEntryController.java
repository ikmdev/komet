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

import dev.ikm.komet.framework.Identicon;
import dev.ikm.komet.framework.search.HighlightedSegments;
import dev.ikm.komet.framework.view.ObservableViewNoOverride;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.events.MakeConceptWindowEvent;
import dev.ikm.komet.kview.events.MakeKLWindowEvent;
import dev.ikm.komet.kview.events.ShowNavigationalPanelEvent;
import dev.ikm.komet.kview.events.genediting.MakeGenEditingWindowEvent;
import dev.ikm.komet.layout.editor.StandardEditorWindows;
import dev.ikm.tinkar.common.id.PublicId;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.coordinate.stamp.calculator.Latest;
import dev.ikm.tinkar.entity.ConceptEntity;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.EntityVersion;
import dev.ikm.tinkar.entity.PatternEntity;
import dev.ikm.tinkar.entity.SemanticEntity;
import dev.ikm.tinkar.events.EvtBus;
import dev.ikm.tinkar.events.EvtBusFactory;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.Pane;
import javafx.scene.text.TextFlow;
import org.carlfx.cognitive.loader.InjectViewModel;
import org.carlfx.cognitive.viewmodel.SimpleViewModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.ikm.komet.kview.mvvm.view.search.NextGenSearchController.getDragAndDropType;
import static dev.ikm.komet.kview.mvvm.view.search.NextGenSearchController.setUpDraggable;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.CURRENT_JOURNAL_WINDOW_TOPIC;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.VIEW_PROPERTIES;

public class SortResultSemanticEntryController  {

    private static final Logger LOG = LoggerFactory.getLogger(SortResultSemanticEntryController.class);

    /** What the entry keeps for itself beside its text: the identicon, the drag grip, the gaps and the paddings. */
    private static final double TEXT_WIDTH_INSET = 70;

    /** The gap between the text and the Retired chip, as the stylesheet spaces the entry. */
    private static final double ENTRY_SPACING = 10;

    @FXML
    private Pane searchEntryContainer;

    @FXML
    private ImageView identicon;

    @FXML
    private TextFlow textFlow;

    @FXML
    private Label retiredLabel;

    @FXML
    private Node dragIndicator;

    @InjectViewModel
    private SimpleViewModel searchEntryViewModel;

    // data fields to populate the concept details window

    private Entity<? extends EntityVersion> entity;

    /** The result shown when a server's search found it, whose component is not loaded until it is opened. */
    private RemoteSemanticResult remoteResult;

    private RemoteEntities remoteEntities = RemoteEntities.FROM_SERVER;

    private EvtBus eventBus;

    private boolean retired;

    private ObservableViewNoOverride windowView;

    @FXML
    public void initialize() {
        eventBus = EvtBusFactory.getDefaultEvtBus();
        dragIndicator.setVisible(false);
        searchEntryContainer.setOnMouseEntered(_ -> dragIndicator.setVisible(true));
        searchEntryContainer.setOnMouseExited(_ ->  dragIndicator.setVisible(false));

        // The entry is as wide as the results list, and its text takes what the entry leaves it.
        // The row's height is worked out from this width.
        searchEntryContainer.widthProperty().subscribe(this::updateTextWidth);
        setRetired(false);


        searchEntryContainer.setOnMouseClicked(mouseEvent -> {
            // double left click opens the KL-driven general-purpose window — for a semantic the
            // journal turns the gen editing event into the standard KL Semantic window;
            // alt + double left click opens the classic window
            if (mouseEvent.getButton().equals(MouseButton.PRIMARY)){
                if (mouseEvent.getClickCount() == 2) {
                    boolean classic = mouseEvent.isAltDown();
                    withEntity(opened -> openWindow(opened, classic));
                }
            }
        });
    }

    private void openWindow(Entity<?> opened, boolean classic) {
        UUID journalTopic = searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC);
        if (classic) {
            eventBus.publish(journalTopic, new MakeConceptWindowEvent(this,
                    MakeConceptWindowEvent.OPEN_ENTITY_COMPONENT, opened));
        } else if (opened instanceof ConceptEntity conceptEntity) {
            eventBus.publish(journalTopic, new MakeKLWindowEvent(this, MakeKLWindowEvent.OPEN_STANDARD_WINDOW,
                    conceptEntity, StandardEditorWindows.CONCEPT_WINDOW));
        } else if (opened instanceof PatternEntity patternEntity) {
            eventBus.publish(journalTopic, new MakeKLWindowEvent(this, MakeKLWindowEvent.OPEN_STANDARD_WINDOW,
                    patternEntity, StandardEditorWindows.PATTERN_WINDOW));
        } else if (opened instanceof SemanticEntity semanticEntity) {
            eventBus.publish(journalTopic, new MakeGenEditingWindowEvent(this,
                    MakeGenEditingWindowEvent.OPEN_GEN_EDIT, semanticEntity,
                    searchEntryViewModel.getPropertyValue(VIEW_PROPERTIES)));
        }
    }

    public void populateConcept(ActionEvent actionEvent) {
        UUID journalTopic = searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC);
        withConcept(concept -> eventBus.publish(journalTopic, new MakeConceptWindowEvent(this,
                MakeConceptWindowEvent.OPEN_CONCEPT_FROM_CONCEPT, concept)));
    }

    public void openInConceptNavigator(ActionEvent actionEvent) {
        UUID journalTopic = searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC);
        withConcept(concept -> eventBus.publish(journalTopic, new ShowNavigationalPanelEvent(this,
                ShowNavigationalPanelEvent.SHOW_CONCEPT_NAVIGATIONAL_FROM_SEMANTIC, concept)));
    }

    public void openAsKLWindow(ActionEvent actionEvent, String windowTitle) {
        UUID journalTopic = searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC);
        withEntity(opened -> eventBus.publish(journalTopic,
                new MakeKLWindowEvent(this, MakeKLWindowEvent.OPEN_ENTITY_FROM_ENTITY, opened, windowTitle)));
    }

    /** Runs {@code action} with this result's concept, a semantic's own when it is one; nothing for a pattern. */
    private void withConcept(Consumer<ConceptEntity<?>> action) {
        withEntity(opened -> {
            if (opened instanceof ConceptEntity<?> concept) {
                action.accept(concept);
            } else if (opened instanceof SemanticEntity<?> semantic) {
                action.accept(Entity.getConceptForSemantic(semantic.nid()).get());
            }
        });
    }

    /**
     * Runs {@code action} with this result's component on the UI thread: at once for a local result,
     * and once the server has given it, with its semantics, for a remote one.
     */
    private void withEntity(Consumer<Entity<?>> action) {
        if (entity != null) {
            action.accept(entity);
            return;
        }
        RemoteSemanticResult result = remoteResult;
        if (result == null) {
            return;
        }
        remoteEntities.load(result.componentIds(), loaded -> {
            // The list reuses its entries: this one may show another result by now.
            if (remoteResult == result) {
                entity = loaded;
            }
            action.accept(loaded);
        });
    }

    /**
     * Shows a result of a search that a server answered, as a local one is shown. What the server sent
     * is shown at once. The rest, which component to drag and whether the semantic itself is retired, is
     * read in the background, from the server when this session does not hold it.
     *
     * @param result the result
     */
    public void showRemote(RemoteSemanticResult result) {
        entity = null;
        remoteResult = result;
        setSemanticText(result.text());
        setIdenticon(Identicon.generateIdenticonImage(publicId(
                result.semanticIds().isEmpty() ? result.componentIds() : result.semanticIds())));
        setRetired(!result.componentActive());
        searchEntryContainer.setUserData(null);
        searchEntryContainer.setOnDragDetected(null);

        ViewProperties viewProperties = searchEntryViewModel.getPropertyValue(VIEW_PROPERTIES);
        Thread.ofVirtual().name("read-search-result").start(() -> {
            try {
                Entity<?> component = EntityHandle.get(PrimitiveData.nid(publicId(result.componentIds()))).orNull();
                Latest<EntityVersion> semantic = result.semanticIds().isEmpty() ? Latest.empty()
                        : viewProperties.nodeView().calculator().latest(PrimitiveData.nid(publicId(result.semanticIds())));
                Platform.runLater(() -> {
                    if (remoteResult != result) {
                        return;
                    }
                    if (component != null) {
                        setUpDraggable(searchEntryContainer, component, getDragAndDropType(component));
                    }
                    semantic.ifPresent(version -> setRetired(!version.active()));
                });
            } catch (RuntimeException e) {
                LOG.warn("Could not read the search result {}: {}", result.componentIds(), e.getMessage());
            }
        });
    }

    private static PublicId publicId(List<UUID> uuids) {
        return PublicIds.of(uuids.toArray(UUID[]::new));
    }

    public boolean isRetired() {
        return retired;
    }

    /**
     * Says whether this result's component is retired. A retired one shows the Retired chip after
     * its text, and the text gives the chip its room.
     */
    public void setRetired(boolean retired) {
        this.retired = retired;
        retiredLabel.setVisible(retired);
        retiredLabel.setManaged(retired);
        updateTextWidth();
    }

    /** The text takes the entry's width less the entry's own insets and, when it shows, the Retired chip. */
    private void updateTextWidth() {
        double chipWidth = retired ? retiredLabel.prefWidth(-1) + ENTRY_SPACING : 0;
        textFlow.setPrefWidth(Math.max(0, searchEntryContainer.getWidth() - TEXT_WIDTH_INSET - chipWidth));
    }

    public void setIdenticon(Image identiconImage) {
        this.identicon.setImage(identiconImage);
    }

    /**
     * Render the semantic's text into the cell's {@link TextFlow}. The input
     * may be a Lucene-formatted highlighted snippet — words wrapped in
     * {@code <B>...</B>} get the {@code highlight} CSS class on their
     * containing {@code StackPane}, matching the per-word visual treatment of
     * the concept-entry cell.
     *
     * <p>Splitting on a single space (not whitespace) preserves Lucene's
     * {@code SimpleHTMLFormatter} output, which wraps each analyzed term
     * individually — so each space-delimited word either contains the markup
     * end-to-end or doesn't contain it at all.
     *
     * @param highlightedString the marked-up snippet, or plain text if no
     *                          highlights apply; may be {@code null} or empty
     */
    public void setSemanticText(String highlightedString) {
        HighlightedSegments.renderHighlightedInto(textFlow, highlightedString, "search-semantic-entry-text");
    }

    public void setData(Entity entity) {
        this.entity = entity;
        this.remoteResult = null;
    }

    /** Sets where a remote result's component is loaded from, in place of the server Komet is connected to. */
    public void setRemoteEntities(RemoteEntities remoteEntities) {
        this.remoteEntities = remoteEntities;
    }

    public void setWindowView(ObservableViewNoOverride windowView) {
        this.windowView = windowView;
    }
}
