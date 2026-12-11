package dev.ikm.komet.kview.controls.skin;

import dev.ikm.tinkar.common.id.Nid;

import dev.ikm.komet.framework.Identicon;
import dev.ikm.komet.framework.search.SearchPanelController;
import dev.ikm.komet.framework.search.SearchResultCell;
import dev.ikm.komet.kview.controls.AutoCompleteTextField;
import dev.ikm.komet.kview.controls.ComponentItem;
import dev.ikm.komet.kview.controls.ComponentItemActions;
import dev.ikm.komet.kview.controls.ConceptTile;
import dev.ikm.komet.kview.controls.KLComponentControl;
import dev.ikm.komet.kview.controls.KLComponentCollectionControl;
import dev.ikm.komet.kview.mvvm.model.DragAndDropInfo;
import dev.ikm.tinkar.common.id.PublicId;
import dev.ikm.tinkar.coordinate.stamp.calculator.LatestVersionSearchResult;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.EntityService;
import dev.ikm.tinkar.terms.EntityFacade;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SkinBase;
import javafx.scene.control.TreeCell;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.function.Function;

import static dev.ikm.komet.framework.dnd.KometClipboard.COMPONENT_DRAG_FORMAT;
import static dev.ikm.komet.framework.dnd.KometClipboard.decodePublicId;
import static dev.ikm.komet.kview.controls.KLConceptNavigatorTreeCell.CONCEPT_NAVIGATOR_DRAG_FORMAT;

/**
 * Default skin implementation for the {@link KLComponentControl} control
 */
public class KLComponentControlSkin extends SkinBase<KLComponentControl> {

    private static final Logger LOG = LoggerFactory.getLogger(KLComponentControl.class);
    private static final String SEARCH_TEXT_VALUE = "search.text.value";

    /**
     * Drag format for component control drag and drop operations from KLComponentControl to KLComponentControl.
     */
    public static final DataFormat COMPONENT_CONTROL_DRAG_REORDER_FORMAT;

    static {
        DataFormat dataFormat = DataFormat.lookupMimeType("application/x-komet-component-control-format");
        COMPONENT_CONTROL_DRAG_REORDER_FORMAT = dataFormat == null ? new DataFormat("application/x-komet-component-control-format") : dataFormat;
    }

    private final Label titleLabel;
    private final StackPane selectedConceptContainer;
    private final StackPane conceptContainer;
    private final HBox aboutToDropHBox;
    private final HBox aboutToRearrangeHBox;
    private final BorderPane doNotDropBorderPane;
    private final StackPane dragHandleIconContainer;

    private AutoCompleteTextField<EntityFacade> typeAheadSearchField;

    /** The component currently rendered by the control; null while the control is empty. */
    private ComponentItem componentItem;

    /**
     * Creates a new KLComponentControlSkin instance, installing the necessary child
     * nodes into the Control {@link javafx.scene.control.Control#getChildrenUnmodifiable() children} list, as
     * well as the necessary input mappings for handling key, mouse, etc. events.
     *
     * @param control The control that this skin should be installed onto.
     */
    public KLComponentControlSkin(KLComponentControl control) {
        super(control);
        control.setFocusTraversable(false);

        titleLabel = new Label();
        titleLabel.getStyleClass().add("editable-title-label");
        titleLabel.textProperty().bind(control.titleProperty());
        titleLabel.managedProperty().bind(titleLabel.visibleProperty());
        titleLabel.visibleProperty().bind(titleLabel.textProperty().isNotEmpty());

        selectedConceptContainer = new StackPane();
        selectedConceptContainer.getStyleClass().add("selected-concept-container");
        selectedConceptContainer.managedProperty().bind(selectedConceptContainer.visibleProperty());

        aboutToDropHBox = createDragOverAnimation();
        doNotDropBorderPane = createDoNotDropDragOverAnimation();
        aboutToRearrangeHBox = createDragOverAnimation();

        conceptContainer = new StackPane(createSearchBox(), aboutToDropHBox , doNotDropBorderPane);
        conceptContainer.getStyleClass().add("concept-container");
        conceptContainer.managedProperty().bind(conceptContainer.visibleProperty());
        selectedConceptContainer.visibleProperty().bind(conceptContainer.visibleProperty().not());

        dragHandleIconContainer = new StackPane();
        dragHandleIconContainer.getStyleClass().add("drag-handle-icon-container");
        dragHandleIconContainer.visibleProperty().bind(control.showDragHandleProperty());
        dragHandleIconContainer.managedProperty().bind(control.managedProperty());

        getChildren().addAll(titleLabel, selectedConceptContainer, conceptContainer, aboutToRearrangeHBox, dragHandleIconContainer);

        setupDragNDrop();

        registerChangeListener(getSkinnable().entityProperty(), entity -> {
            if (control.isEmpty()) {
               selectedConceptContainer.getChildren().clear();
               conceptContainer.setVisible(true);
               componentItem = null;

               typeAheadSearchField.clear();
            }
        });

        control.entityProperty().addListener((observable, oldValue, newValue) -> {
            if (!control.isEmpty()) {
                addConceptNode(control.getEntity(), control.getComponentNameRenderer());
            }
        });
        if (!control.isEmpty()) {
            addConceptNode(control.getEntity(), control.getComponentNameRenderer());
        }

    }

    /** {@inheritDoc} */
    @Override
    public void dispose() {
        super.dispose();
        unregisterChangeListeners(getSkinnable().entityProperty());
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double contentX, double contentY, double contentWidth, double contentHeight) {
        double labelPrefWidth = titleLabel.isManaged() ? titleLabel.prefWidth(-1) : 0;
        double labelPrefHeight = titleLabel.isManaged() ? titleLabel.prefHeight(labelPrefWidth) : 0;
        Insets padding = getSkinnable().getPadding();
        double x = contentX + padding.getLeft();
        double y = contentY + padding.getTop();
        titleLabel.resizeRelocate(x, y, labelPrefWidth, labelPrefHeight);
        y += labelPrefHeight;
        selectedConceptContainer.resizeRelocate(x, y, contentWidth - padding.getRight() - x, contentHeight - padding.getBottom() - y);
        conceptContainer.resizeRelocate(x, y, contentWidth - padding.getRight() - x, contentHeight - padding.getBottom() - y);
        aboutToRearrangeHBox.resizeRelocate(x, y, contentWidth - padding.getRight() - x, contentHeight - padding.getBottom() - y);
    }

    /**
     * There are three types of DND operations:
     * - Drop a component over an empty KLComponentControl
     * - Rearrange non-empty KLComponentControls that belong to a KLComponentCollectionControl
     * - Drag a component out of a non-empty KLComponentControl, to be dropped anywhere a
     * component dragged from a read only control can be dropped (a journal, another control, ...)
     * A drag from a non-empty control offers the last two at once: the dragboard carries both
     * the rearrange and the component formats, and the drop target decides which one to honor.
     */
    private void setupDragNDrop() {
        KLComponentControl control = getSkinnable();
        control.setOnDragOver(event -> {
            if (isRearrangeDrag(event)) {
                event.acceptTransferModes(TransferMode.MOVE);
            } else if(event.getGestureSource() != control && event.getDragboard().hasContent(COMPONENT_DRAG_FORMAT)) {
                event.acceptTransferModes(TransferMode.COPY);
            } else if (event.getGestureSource() != control && event.getDragboard().hasString()) {
                if (isFilterAllowedWhileDragAndDropping(event)) {
                    event.acceptTransferModes(TransferMode.COPY_OR_MOVE);
                } else {
                    event.acceptTransferModes(TransferMode.NONE);
                }
            } else if (event.getDragboard().hasContent(CONCEPT_NAVIGATOR_DRAG_FORMAT)) {
                event.acceptTransferModes(TransferMode.COPY);
            }

            event.consume();
        });

        control.setOnDragEntered(event -> {
            if (event.getGestureSource() != control &&
                    (event.getDragboard().hasString() || event.getDragboard().hasContent(COMPONENT_DRAG_FORMAT))) {
                conceptContainer.setOpacity(.90);
                if (isRearrangeDrag(event)) {
                    aboutToRearrangeHBox.setVisible(true);
                } else if (!isFilterAllowedWhileDragAndDropping(event)) {
                    doNotDropBorderPane.setVisible(true);  // show error message.
                } else {
                    aboutToDropHBox.setVisible(true);
                }
            } else if (event.getDragboard().hasContent(CONCEPT_NAVIGATOR_DRAG_FORMAT)) {
                aboutToDropHBox.setVisible(true);
            }
            event.consume();
        });

        control.setOnDragExited(event -> {
            conceptContainer.setOpacity(1);
            aboutToRearrangeHBox.setVisible(false);
            aboutToDropHBox.setVisible(false);
            doNotDropBorderPane.setVisible(false);
            event.consume();
        });

        control.setOnDragDetected(ev -> {
            if (!control.isEmpty()) {
                Dragboard dragboard = control.startDragAndDrop(TransferMode.COPY_OR_MOVE);
                ClipboardContent clipboardContent = ComponentItemActions.buildClipboardContent(componentItem);
                if (control.getParent() instanceof KLComponentCollectionControl) {
                    clipboardContent.put(COMPONENT_CONTROL_DRAG_REORDER_FORMAT, "component-control");
                    control.setUserData(control.getEntity().publicId());
                }
                dragboard.setContent(clipboardContent);
                ComponentItemActions.setDragView(dragboard, componentItem, control);
            }
            ev.consume();
        });

        control.setOnDragDropped(event -> {
            Dragboard dragboard = event.getDragboard();

            if (isRearrangeDrag(event)) {
                // The containing collection performs the rearrange on this same event once it
                // bubbles up to its skin, so leave it unconsumed here.
                return;
            }

            if (dragboard.hasString() && !(event.getGestureSource() instanceof KLComponentControl)) {
                // drop concept
                if (!isFilterAllowedWhileDragAndDropping(event)) {
                    event.setDropCompleted(false);
                    event.consume();
                    return;
                }
            }

            if (event.getDragboard().hasContent(COMPONENT_DRAG_FORMAT)) {
                String encoded = (String) event.getDragboard().getContent(COMPONENT_DRAG_FORMAT);
                PublicId publicId = decodePublicId(encoded);

                EntityHandle.get(publicId).ifPresent(entity -> {
                    control.setEntity(entity.toProxy());
                    addConceptNode(entity.toProxy(), control.getComponentNameRenderer());

                    event.setDropCompleted(true);
                    event.consume();
                    return;
                });
            }

            if (event.getDragboard().hasContent(CONCEPT_NAVIGATOR_DRAG_FORMAT) ) {
                List list = (List) event.getDragboard().getContent(CONCEPT_NAVIGATOR_DRAG_FORMAT);
                if (!list.isEmpty() && list.get(0) instanceof List) {
                    // Dropping multiple concepts
                    if (getSkinnable().getOnDroppingMultipleConcepts() != null) {
                        getSkinnable().getOnDroppingMultipleConcepts().accept(list);
                        event.setDropCompleted(true);
                        event.consume();
                        return;
                    }
                }
            }

            long nid = extractNid(event);
            if (!Nid.isNone(nid)) {  //
                EntityFacade entity = EntityHandle.get(nid).expectEntity().toProxy();

                control.setEntity(entity);
                addConceptNode(entity, control.getComponentNameRenderer());

                event.setDropCompleted(true);
                event.consume();
            }
        });
    }


//    TODO: Refactor code below to detect a drag event and to extract a nid (int) from a ui cell or node. The outside
//          caller (user of this control) should be able to supply a dictionary to determine if a user is permitted to
//          drag item into this control. For now the following functions detect if the dnd item is from a source for
//          backwards compatibility.
//          e.g., This control should allow a user to drag a concept from classic concept navigator.

    /**
     * Returns true if the user is allowed to drag and drop an item (source) to this control (destination).
     * @param dragEvent event A drag event {@link DragEvent} from a JavaFX {@link Node}.
     * @return Returns true if the user is allowed to drag and drop an item (source) to this control (destination).
     */
    private boolean isFilterAllowedWhileDragAndDropping(DragEvent dragEvent) {
        boolean isFromOutsideControl = dragEvent.getDragboard().hasContent(COMPONENT_DRAG_FORMAT);

        // Detect classic concept navigator to drag and drop concepts
        boolean classicConceptNavigatorDnD = isFromClassicConceptNav(dragEvent); // and the allowed filter returns true

        // Detect classic search to drag and drop components (concepts and semantics)
        boolean classicSearchDnD = isFromClassicSearch(dragEvent);

        // Detect new concept navigator to drag and drop concepts
        boolean nextGenConceptNavigatorDnD = isFromNexGenConceptNav(dragEvent);

        // Existing checks for next gen search navigator items to drag.
        boolean nextGenSearchDnD =  isADragAndDropInfo(dragEvent);

        return classicConceptNavigatorDnD || classicSearchDnD || nextGenConceptNavigatorDnD || nextGenSearchDnD || isFromOutsideControl;
    }

    /**
     * Returns true if user dragged item contains a DragAndDropInfo record. Record will contain a concept from
     * the next gen search or pattern/semantic navigator, otherwise false.
     * @param dragEvent A drag event {@link DragEvent} from a JavaFX {@link Node}.
     * @return Returns true if user dragged a concept from the next gen search or pattern/semantic navigator, otherwise false.
     */
    private boolean isADragAndDropInfo(DragEvent dragEvent) {
        // Existing checks for next gen search navigator and pattern nav items to drag.
        boolean isValidDnD =  dragEvent.getGestureSource() instanceof Node source // and the gesture source is a Node
                && source.getUserData() instanceof DragAndDropInfo dropInfo // whose user data is DragAndDropInfoEntityProxy
                && dropInfo.publicId() != null // with a non-null publicId
                && getSkinnable().getComponentAllowedFilter().test(dropInfo.publicId()); // and the allowed filter returns true
        return isValidDnD;
    }

    /**
     * TODO: Refactor the allow dnd code and the extract nid code to be outside of this component.
     * Returns a nid (int) representing a unique database identifier of a given entity. A component's nid is extracted from
     * the drag event. When return a zero (the entity is invalid).
     * @param dragEvent A drag event {@link DragEvent} from a JavaFX {@link Node}.
     * @return Returns a nid (int) representing a unique database identifier of a given entity. A component's nid is extracted from
     */
    private long extractNid(DragEvent dragEvent) {
        if (isADragAndDropInfo(dragEvent)) {
            DragAndDropInfo dropInfo = (DragAndDropInfo) ((Node)dragEvent.getGestureSource()).getUserData();
            return EntityService.get().nidForPublicId(dropInfo.publicId());
        }
        if (isFromClassicConceptNav(dragEvent)) {
            TreeCell treeCell = (TreeCell) dragEvent.getGestureSource();  // and the gesture source is a TreeCell Node
            EntityFacade entityFacade = (EntityFacade) treeCell.getTreeItem().getValue();
            return entityFacade.nid();
        }
        if (isFromClassicSearch(dragEvent)) {
            SearchResultCell searchResultCell = (SearchResultCell) dragEvent.getGestureSource();
            Object value = searchResultCell.getTreeItem().getValue();
            if (value instanceof SearchPanelController.NidTextRecord nidTextRecord) {
                return nidTextRecord.nid();
            } else if (value instanceof LatestVersionSearchResult latestVersionSearchResult) {
                return latestVersionSearchResult.latestVersion().get().nid();
            }
        }
        if (isFromNexGenConceptNav(dragEvent)) {
            ConceptTile conceptTile = (ConceptTile) dragEvent.getGestureSource();
            return conceptTile.getConcept().getValue().nid();
        }
        return Integer.MIN_VALUE;
    }

    /**
     * Returns true if user dragged a concept from the classic concept navigator, otherwise false.
     * @param dragEvent A drag event {@link DragEvent} from a JavaFX {@link Node}.
     * @return Returns true if user dragged a concept from the classic concept navigator, otherwise false.
     */
    private boolean isFromClassicConceptNav(DragEvent dragEvent) {
        // Detect classic concept navigator to drag and drop concepts
        boolean isValidDnD = dragEvent.getGestureSource() instanceof TreeCell source // and the gesture source is a TreeCell Node
                && source.getTreeItem().getValue() instanceof EntityFacade conceptFacade // whose tree item is an entity facade
                && getSkinnable().getComponentAllowedFilter().test(conceptFacade.publicId()); // and the allowed filter returns true
        return isValidDnD;
    }

    /**
     * Returns true if user dragged a component from the classic search controller, otherwise false.
     * @param dragEvent A drag event {@link DragEvent} from a JavaFX {@link Node}.
     * @return Returns true if user dragged a component from the classic search controller, otherwise false.
     */
    private boolean isFromClassicSearch(DragEvent dragEvent) {
        // Detect classic concept navigator to drag and drop concepts
        boolean isValidDnD = dragEvent.getGestureSource() instanceof SearchResultCell source // and the gesture source is a TreeCell Node
                &&
                (source.getTreeItem().getValue() instanceof SearchPanelController.NidTextRecord ||
                        source.getTreeItem().getValue()  instanceof LatestVersionSearchResult); // whose tree item is LatestVersionSearchResult

        return isValidDnD;
    }

    /**
     * Returns true if user dragged a concept from the new concept navigator, otherwise false.
     * @param dragEvent A drag event {@link DragEvent} from a JavaFX {@link Node}.
     * @return Returns true if user dragged a concept from the new concept navigator, otherwise false.
     */
    @SuppressWarnings("removal")
    private boolean isFromNexGenConceptNav(DragEvent dragEvent) {
        if (dragEvent.getDragboard().hasContent(CONCEPT_NAVIGATOR_DRAG_FORMAT)) {
            Object uuidsContent = dragEvent.getDragboard().getContent(CONCEPT_NAVIGATOR_DRAG_FORMAT);
            if (uuidsContent instanceof List list) {
                if (!list.isEmpty() && list.get(0) instanceof UUID[]) {
                    Entity<?> entity = EntityHandle.get(EntityService.get().nidForUuids((UUID[]) list.get(0))).expectEntity();
                    return getSkinnable().getComponentAllowedFilter().test(entity.publicId());
                } else if (uuidsContent instanceof List<?>) {
                    // Drag & dropping multiple concepts
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Returns true if the given drag is a rearrange of components within a
     * {@link KLComponentCollectionControl}: it was started by a component control that put the
     * rearrange format on the dragboard, and this control is itself a collection member, so the
     * drop is left to the collection skin.
     */
    private boolean isRearrangeDrag(DragEvent event) {
        return event.getDragboard().hasContent(COMPONENT_CONTROL_DRAG_REORDER_FORMAT)
                && event.getGestureSource() instanceof KLComponentControl
                && getSkinnable().getParent() instanceof KLComponentCollectionControl;
    }

    private HBox createSearchBox() {
        KLComponentControl control = getSkinnable();

        typeAheadSearchField = new AutoCompleteTextField<>();

        StackPane typeAheadSearchFieldContainer = new StackPane();
        typeAheadSearchFieldContainer.getStyleClass().add("search-field-container");

        typeAheadSearchField.getStyleClass().add("concept-text-field");
        typeAheadSearchField.textProperty().subscribe(text -> getSkinnable().getProperties().put(SEARCH_TEXT_VALUE, text));
        typeAheadSearchField.setFocusTraversable(true);

        // Type ahead setup
        typeAheadSearchField.valueProperty().subscribe(() -> {
            if (control.getComponentAllowedFilter().test(typeAheadSearchField.getValue().publicId())) {
                control.setEntity(typeAheadSearchField.getValue());
            }
        });
        typeAheadSearchField.completerProperty().bind(getSkinnable().completerProperty());
        typeAheadSearchField.converterProperty().bind(getSkinnable().typeAheadStringConverterProperty());
        typeAheadSearchField.suggestionsCellFactoryProperty().bind(getSkinnable().suggestionsCellFactoryProperty());
        typeAheadSearchField.popupHeaderPaneProperty().bind(getSkinnable().typeAheadHeaderPaneProperty());

        typeAheadSearchField.getPopupStyleClasses().add("component-popup");
        typeAheadSearchField.setSuggestionsNodeHeight(41);

        // search prompt
        Label searchPrompt = new Label();
        searchPrompt.textProperty().bind(control.promptTextProperty().orElse(getString("textfield.prompt.text")));
        searchPrompt.getStyleClass().add("search-prompt");
        searchPrompt.setFocusTraversable(false);

        // The standard prompt goes when the search takes the cursor. A prompt the owner set says what
        // this search is for, and stays until the first character.
        searchPrompt.visibleProperty().bind(
                typeAheadSearchField.textProperty().isEmpty()
                        .and
                (typeAheadSearchField.focusedProperty().not().or(control.promptTextProperty().isNotNull()))
        );

        searchPrompt.setMouseTransparent(true);

        typeAheadSearchFieldContainer.getChildren().addAll(typeAheadSearchField, searchPrompt);

        HBox.setHgrow(typeAheadSearchFieldContainer, Priority.ALWAYS);

        Region searchRegion = new Region();
        searchRegion.getStyleClass().add("concept-filter-region");
        Button filterButton = new Button(null, searchRegion);
        filterButton.getStyleClass().add("concept-filter-button");
        filterButton.setFocusTraversable(false);

        HBox searchBox = new HBox(typeAheadSearchFieldContainer, filterButton);
        searchBox.getStyleClass().add("concept-search-box");

        typeAheadSearchField.setSkin(new AutoCompleteTextFieldSkin<>(typeAheadSearchField) {

            @Override
            protected double getPopupWidth() {
                return searchBox.getWidth() - searchBox.getInsets().getLeft() - searchBox.getInsets().getRight() - 1.5;
            }
        });


        return searchBox;
    }

    private HBox createDragOverAnimation() {
        Region iconRegion = new Region();
        iconRegion.getStyleClass().add("concept-drag-and-drop-icon");
        Label dragAndDropLabel = new Label(getString("textfield.drag.text"), iconRegion);
        HBox aboutToDropHBox = new HBox(dragAndDropLabel);
        aboutToDropHBox.setAlignment(Pos.CENTER);
        aboutToDropHBox.getStyleClass().add("concept-drop-area");
        aboutToDropHBox.managedProperty().bind(aboutToDropHBox.visibleProperty());
        aboutToDropHBox.setVisible(false);
        return aboutToDropHBox;
    }

    /***
     * This method show the error message to let user know tht the value is duplicate.
     * @return hbox
     */
    private BorderPane createDoNotDropDragOverAnimation(){
        // Initialize the borderpane
        BorderPane borderPane = new BorderPane();
        StackPane stackPane = new StackPane();
        //add stackPane to right of borderPane.
        borderPane.setRight(stackPane);

        Region iconRegion = new Region();
        iconRegion.getStyleClass().add("concept-donot-drag-and-drop-icon");
        // add Region/Icon to the stackpane
        stackPane.getChildren().add(iconRegion);

        Label doNotDragAndDropLabel = new Label(getString("textfield.donot.drag.text"));
        doNotDragAndDropLabel.getStyleClass().add("error-msg-label");
        //Add label to the center of borderpane.
        borderPane.setCenter(doNotDragAndDropLabel);

        borderPane.getStyleClass().add("concept-donot-drop-area");
        borderPane.managedProperty().bind(borderPane.visibleProperty());
        borderPane.setVisible(false);
        return borderPane;
    }


    private void addConceptNode(EntityFacade entity, Function<EntityFacade, String> componentNameLabelFunction) {
        ImageView imageView = new ImageView();
        imageView.setFitWidth(16);
        imageView.setFitHeight(16);
        if (entity != null && entity.publicId() != null) {
            Image identicon = Identicon.generateIdenticonImage(entity.publicId());
            imageView.setImage(identicon);
        }
        imageView.setFocusTraversable(false);
        HBox imageViewWrapper = new HBox();
        imageViewWrapper.setAlignment(Pos.CENTER);
        imageViewWrapper.getChildren().add(imageView);
        imageViewWrapper.getStyleClass().add("image-view-container");

        Label componentNameLabel = new Label(componentNameLabelFunction.apply(entity));

        componentNameLabel.getStyleClass().add("selected-concept-description");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        StackPane dragHandleIcon = new StackPane();
        dragHandleIcon.getStyleClass().add("drag-handle-icon");
        dragHandleIconContainer.getChildren().add(dragHandleIcon);
        dragHandleIcon.setFocusTraversable(false);

        Region buttonRegion = new Region();
        buttonRegion.getStyleClass().add("selected-concept-discard-region");
        Button closeButton = new Button(null, buttonRegion);
        closeButton.getStyleClass().add("selected-concept-discard-button");
        closeButton.setOnMouseClicked(event -> {
            if (getSkinnable().getOnRemoveAction() != null) {
                getSkinnable().getOnRemoveAction().handle(new ActionEvent());
            }
            typeAheadSearchField.requestFocus();
        });
        closeButton.setAlignment(Pos.CENTER_RIGHT);
        closeButton.setFocusTraversable(false);

        HBox selectedConcept = new HBox(imageViewWrapper, componentNameLabel, spacer, dragHandleIconContainer, closeButton);
        selectedConcept.getStyleClass().add("concept-selected-entity-box");
        selectedConcept.setAlignment(Pos.CENTER_LEFT);
        HBox.setMargin(selectedConceptContainer, new Insets(8));

        componentItem = new ComponentItem(componentNameLabel.getText(), imageView.getImage(),
                entity.publicId(), EntityHandle.get(entity.nid()).isConcept());

        selectedConcept.setOnContextMenuRequested(event -> {
            ComponentItemActions.buildContextMenu(selectedConcept, componentItem)
                    .show(selectedConcept, event.getScreenX(), event.getScreenY());
            event.consume();
        });

        selectedConceptContainer.getChildren().add(selectedConcept);
        conceptContainer.setVisible(false);
    }

    private static String getString(String key) {
        return ResourceBundle.getBundle("dev.ikm.komet.kview.controls.component-control").getString(key);
    }
}
