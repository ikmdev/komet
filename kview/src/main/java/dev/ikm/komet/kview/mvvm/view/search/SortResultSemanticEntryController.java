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

import dev.ikm.komet.framework.search.HighlightedSegments;
import dev.ikm.komet.framework.view.ObservableViewNoOverride;
import dev.ikm.komet.kview.events.MakeConceptWindowEvent;
import dev.ikm.komet.kview.events.MakeKLWindowEvent;
import dev.ikm.komet.kview.events.ShowNavigationalPanelEvent;
import dev.ikm.komet.kview.events.genediting.MakeGenEditingWindowEvent;
import dev.ikm.komet.layout.editor.StandardEditorWindows;
import dev.ikm.tinkar.entity.ConceptEntity;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityVersion;
import dev.ikm.tinkar.entity.PatternEntity;
import dev.ikm.tinkar.entity.SemanticEntity;
import dev.ikm.tinkar.events.EvtBus;
import dev.ikm.tinkar.events.EvtBusFactory;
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

import java.util.UUID;

import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.CURRENT_JOURNAL_WINDOW_TOPIC;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.VIEW_PROPERTIES;

public class SortResultSemanticEntryController  {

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
                    UUID journalTopic = searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC);
                    if (mouseEvent.isAltDown()) {
                        eventBus.publish(journalTopic, new MakeConceptWindowEvent(this,
                                MakeConceptWindowEvent.OPEN_ENTITY_COMPONENT, entity));
                    } else if (entity instanceof ConceptEntity conceptEntity) {
                        eventBus.publish(journalTopic, new MakeKLWindowEvent(this, MakeKLWindowEvent.OPEN_STANDARD_WINDOW,
                                conceptEntity, StandardEditorWindows.CONCEPT_WINDOW));
                    } else if (entity instanceof PatternEntity patternEntity) {
                        eventBus.publish(journalTopic, new MakeKLWindowEvent(this, MakeKLWindowEvent.OPEN_STANDARD_WINDOW,
                                patternEntity, StandardEditorWindows.PATTERN_WINDOW));
                    } else if (entity instanceof SemanticEntity semanticEntity) {
                        eventBus.publish(journalTopic, new MakeGenEditingWindowEvent(this,
                                MakeGenEditingWindowEvent.OPEN_GEN_EDIT, semanticEntity,
                                searchEntryViewModel.getPropertyValue(VIEW_PROPERTIES)));
                    }
                }
            }
        });
    }

    public void populateConcept(ActionEvent actionEvent) {
        UUID journalTopic = searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC);
        if (entity instanceof ConceptEntity conceptEntity) {
            eventBus.publish(journalTopic, new MakeConceptWindowEvent(this,
                    MakeConceptWindowEvent.OPEN_CONCEPT_FROM_CONCEPT, conceptEntity));
        } else if (entity instanceof SemanticEntity semanticEntity) {
           ConceptEntity conceptEntity = Entity.getConceptForSemantic(semanticEntity.nid()).get();
            eventBus.publish(journalTopic, new MakeConceptWindowEvent(this,
                    MakeConceptWindowEvent.OPEN_CONCEPT_FROM_CONCEPT, conceptEntity));
        }
    }

    public void openInConceptNavigator(ActionEvent actionEvent) {
        if(entity instanceof ConceptEntity conceptEntity) {
            eventBus.publish(searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC), new ShowNavigationalPanelEvent(this, ShowNavigationalPanelEvent.SHOW_CONCEPT_NAVIGATIONAL_FROM_SEMANTIC, conceptEntity));
        } else if (entity instanceof SemanticEntity semanticEntity) {
            ConceptEntity conceptEntity = Entity.getConceptForSemantic(semanticEntity.nid()).get();
            eventBus.publish(searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC), new ShowNavigationalPanelEvent(this, ShowNavigationalPanelEvent.SHOW_CONCEPT_NAVIGATIONAL_FROM_SEMANTIC, conceptEntity));
        }
    }

    public void openAsKLWindow(ActionEvent actionEvent, String windowTitle) {
        UUID journalTopic = searchEntryViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC);
        eventBus.publish(journalTopic,
                new MakeKLWindowEvent(this, MakeKLWindowEvent.OPEN_ENTITY_FROM_ENTITY, entity, windowTitle));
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
    }

    public void setWindowView(ObservableViewNoOverride windowView) {
        this.windowView = windowView;
    }
}
