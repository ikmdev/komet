package dev.ikm.komet.kview.mvvm.view.navigation;

import dev.ikm.komet.framework.Identicon;
import dev.ikm.komet.framework.dnd.KometClipboard;
import dev.ikm.komet.framework.dnd.KonceptDragSource;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.mvvm.model.DragAndDropInfo;
import dev.ikm.komet.kview.mvvm.model.DragAndDropType;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.terms.EntityFacade;
import dev.ikm.komet.framework.settings.KonceptGlyphSettings;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.image.ImageView;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.function.Function;

/**
 * A ListCell for the Pattern Semantic.
 */
public class PatternSemanticListCell extends ListCell<Object> {

    private static final Logger LOG = LoggerFactory.getLogger(PatternSemanticListCell.class);

    private Function<Long, String> fetchDescriptionByNid;
    private Function<EntityFacade, String> fetchDescriptionByFacade;
    private ViewProperties viewProperties;

    private HBox hbox;
    private Label label;
    private SemanticTooltip tooltip;
    private final ImageView identicon = new ImageView();

    /** Whether the list the cell is in has focus. */
    private boolean listFocused;

    private EntityHandle currentEntityHandle;
    private String currentSemanticTitle;

    public PatternSemanticListCell(Function<Long, String> fetchDescriptionByNid,
                                   ViewProperties viewProperties) {

        this.fetchDescriptionByNid = fetchDescriptionByNid;
        this.viewProperties = viewProperties;

        setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        // The row takes the list's width rather than asking for its content's: a long title would
        // otherwise widen the list and bring in a horizontal scrollbar, which steals height and
        // then a vertical one.
        setPrefWidth(0);

        label = new Label();
        label.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(label, Priority.ALWAYS);
        // The label's graphic is the semantic's identicon, which follows the side panel's setting
        // for as long as the cell is shown.
        KonceptGlyphSettings.showSidePanelIdenticons().when(KonceptGlyphSettings.liveFor(this))
                .subscribe(shown -> label.setContentDisplay(shown ? ContentDisplay.LEFT : ContentDisplay.TEXT_ONLY));

        tooltip = new SemanticTooltip(viewProperties);
        tooltip.setOnShowing(windowEvent ->
            currentEntityHandle.ifSemantic(currentSemanticEntity ->
                    tooltip.update(currentSemanticEntity, currentSemanticTitle)));

        label.setTooltip(tooltip);

        hbox = new HBox();
        hbox.getStyleClass().add("pattern-instance-hbox");
        hbox.getChildren().add(label);
        StackPane stackPane = new StackPane();
        hbox.getChildren().add(stackPane);
        stackPane.getStyleClass().add("pattern-instance-hover-icon");
        label.getStyleClass().add("pattern-instance");

        identicon.setFitWidth(16);
        identicon.setFitHeight(16);
        hoverProperty().subscribe(this::updateIdenticonEmphasis);
        selectedProperty().subscribe(this::updateIdenticonEmphasis);
        listViewProperty().flatMap(ListView::focusedProperty).orElse(false).subscribe(focused -> {
            listFocused = focused;
            updateIdenticonEmphasis();
        });
    }

    /**
     * As in the concept navigator: the identicon is in full colour on the hovered row, and on the
     * selected row while its list has focus; muted on the others. Every pattern has a list of its
     * own, so without the focus each would keep a row standing out.
     */
    private void updateIdenticonEmphasis() {
        Identicon.setMuted(identicon, !(isHover() || (isSelected() && listFocused)));
    }

    @Override
    protected void updateItem(Object item, boolean empty) {
        super.updateItem(item, empty);
        //setGraphic(null);
        if (item != null && !empty) {
            if (item instanceof String stringItem) {
                setContentDisplay(ContentDisplay.TEXT_ONLY);
                setText(stringItem);
            } else if (item instanceof Long nid) {
                String entityDescriptionText = fetchDescriptionByNid.apply(nid);
                currentEntityHandle = EntityHandle.get(nid);
                setContentDisplay(ContentDisplay.GRAPHIC_ONLY);

                currentSemanticTitle = entityDescriptionText;
                label.setText(currentSemanticTitle);

                currentEntityHandle.ifPresent(entity -> {
                    identicon.setImage(Identicon.generateIdenticonImage(entity.publicId()));
                    label.setGraphic(identicon);
                });

                setGraphic(hbox);
                // make ListCell (row) draggable to the desktop
                currentEntityHandle.ifSemantic( semanticEntity -> {
                    setUpDraggable(hbox, semanticEntity, DragAndDropType.SEMANTIC);
                });

            }
        } else {
            setGraphic(null);
        }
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

            // Standard-size drag image with canonical cursor placement (right of the identicon).
            KonceptDragSource.setDragView(dragboard, node);

            // Place the content on the dragboard
            dragboard.setContent(content);

            // Log the drag event details for debugging or auditing
            LOG.info("Drag detected on node: " + mouseEvent.toString());

            // Consume the mouse event to prevent further processing
            mouseEvent.consume();
        });
    }

}
