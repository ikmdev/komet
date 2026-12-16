package dev.ikm.komet.kview.mvvm.view.navigation;

import dev.ikm.komet.framework.Identicon;
import dev.ikm.komet.framework.controls.KonceptBadge;
import dev.ikm.komet.framework.settings.KometSettings;
import dev.ikm.komet.framework.settings.KonceptGlyphSettings;
import dev.ikm.komet.framework.settings.TextSize;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.common.ViewCalculatorUtils;
import dev.ikm.komet.kview.controls.KometIcon;
import dev.ikm.komet.kview.events.MakeConceptWindowEvent;
import dev.ikm.komet.kview.events.MakeKLWindowEvent;
import dev.ikm.komet.kview.events.genediting.MakeGenEditingWindowEvent;
import dev.ikm.komet.kview.events.pattern.MakePatternWindowEvent;
import dev.ikm.komet.layout.editor.StandardEditorWindows;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.EntityService;
import dev.ikm.tinkar.events.EvtBusFactory;
import dev.ikm.tinkar.terms.EntityFacade;
import dev.ikm.tinkar.terms.PatternFacade;

import org.carlfx.cognitive.loader.InjectViewModel;
import org.carlfx.cognitive.viewmodel.SimpleViewModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Subscription;

import java.text.NumberFormat;
import java.util.Optional;
import java.util.function.Function;

import static dev.ikm.komet.kview.controls.KometIcon.IconValue.PLUS;
import static dev.ikm.komet.kview.controls.KometIcon.IconValue.TRASH;
import static dev.ikm.komet.kview.mvvm.view.navigation.PatternNavEntryController.PatternNavEntry.INSTANCES;
import static dev.ikm.komet.kview.mvvm.view.navigation.PatternNavEntryController.PatternNavEntry.PATTERN_FACADE;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.CURRENT_JOURNAL_WINDOW_TOPIC;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.VIEW_PROPERTIES;

public class PatternNavEntryController {
    private static final Logger LOG = LoggerFactory.getLogger(PatternNavEntryController.class);

    private static final int LIST_VIEW_CELL_SIZE = 40;
    public enum PatternNavEntry{
        PATTERN_FACADE,
        INSTANCES,
    }
    @FXML
    private HBox patternEntryHBox;

    @FXML
    private HBox semanticElementHBox;

    @FXML
    private VBox mainVBox;
    /** The badge's ambient font in a pattern row: 16px at the Default text size, scaling with it. */
    private static final double PATTERN_ROW_FONT_EM = 16.0 / TextSize.DEFAULT_FONT_SIZE;

    /** Follows the text size while the row is on a scene; null while it is not. */
    private Subscription textSizeSubscription;

    /** Hands the instances to the list on the first expansion; null once that has happened. */
    private Subscription instancesOnFirstExpand;

    /** Slot for the koncept atom — see {@code pattern-nav-entry.fxml}. */
    @FXML
    private HBox patternBadgeBox;

    @FXML
    private StackPane dragHandleAffordance;

    @FXML
    private ContextMenu contextMenu;

    @FXML
    private TitledPane instancesTitledPane;

    @FXML
    private ListView<Object> patternInstancesListView;

    /** How many instances a reference-component filter lists; the rest are counted by the window. */
    private static final int MAX_FILTERED_INSTANCES = 150;

    private static final PseudoClass NO_MATCH = PseudoClass.getPseudoClass("no-match");

    /** The pattern this entry is for. */
    private EntityFacade patternFacade;

    /** Count of the instances a reference-component filter kept, shown on the SEMANTIC ELEMENTS bar. */
    private final Label filterMatchCount = new Label();

    /** The pane's expansion before a reference-component filter expanded or collapsed it. */
    private boolean expandedBeforeFilter;

    /** Whether a reference-component filter is on the entry. */
    private boolean filtered;

    /** Whether the current filter kept any instance. */
    private boolean filterMatches;

    @InjectViewModel
    private SimpleViewModel instancesViewModel;

    @FXML
    private void initialize() {

        instancesTitledPane.setExpanded(false);
        dragHandleAffordance.setVisible(false);
        contextMenu = new ContextMenu();
        contextMenu.setHideOnEscape(true);
        patternEntryHBox.setOnMouseEntered(mouseEvent -> dragHandleAffordance.setVisible(true));
        patternEntryHBox.setOnMouseExited(mouseEvent -> {
            if (!contextMenu.isShowing()) {
                dragHandleAffordance.setVisible(false);
            }
        });

        instancesTitledPane.expandedProperty().addListener((obs, wasExpanded, isNowExpanded) -> {
            if (isNowExpanded) {
                if (!mainVBox.getStyleClass().contains("search-entry-title-pane-pattern")) {
                    mainVBox.getStyleClass().add("search-entry-title-pane-pattern");
                }
            } else {
                mainVBox.getStyleClass().remove("search-entry-title-pane-pattern");
            }
        });

        KometIcon kometPlusIcon = KometIcon.create(PLUS,"icon-klcontext-menu");
        KometIcon kometTrashIcon = KometIcon.create(TRASH, "icon-klcontext-menu");

        MenuItem addNewSemanticElement = new MenuItem("Add New Semantic Element",kometPlusIcon);
        MenuItem addNewSemanticElementClassic = new MenuItem("Add New Semantic Element (Classic Window)",
                KometIcon.create(PLUS,"icon-klcontext-menu"));
        MenuItem removeSemanticElement = new MenuItem("Remove",kometTrashIcon);
        contextMenu.getItems().addAll(addNewSemanticElement,addNewSemanticElementClassic,removeSemanticElement);
        this.contextMenu.getStyleClass().add("klcontext-menu");

        //Context Menu appears on the Pattern tile and Six Dots Icon as well.
        semanticElementHBox.setOnContextMenuRequested(contextMenuEvent ->
                contextMenu.show(semanticElementHBox,contextMenuEvent.getScreenX(),contextMenuEvent.getScreenY())
        );

        patternFacade = instancesViewModel.getPropertyValue(PATTERN_FACADE);
        addNewSemanticElement.setOnAction(actionEvent -> {
            LOG.info("Summon create new Semantic Element. " + patternFacade.description());
            EvtBusFactory.getDefaultEvtBus().publish(instancesViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC),
                    new MakeGenEditingWindowEvent(this,
                        MakeGenEditingWindowEvent.OPEN_GEN_AUTHORING, patternFacade, instancesViewModel.getPropertyValue(VIEW_PROPERTIES)));
        });
        addNewSemanticElementClassic.setOnAction(actionEvent ->
            EvtBusFactory.getDefaultEvtBus().publish(instancesViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC),
                    new MakeGenEditingWindowEvent(this,
                        MakeGenEditingWindowEvent.OPEN_CLASSIC_GEN_AUTHORING, patternFacade, instancesViewModel.getPropertyValue(VIEW_PROPERTIES))));
        removeSemanticElement.setOnAction(actionEvent -> {
            LOG.info("TODO: Verify if the Pattern needs to be removed. "+patternFacade.description());
        });

        ViewProperties vProperties = instancesViewModel.getPropertyValue(VIEW_PROPERTIES);

        // One koncept atom renders the row: identicon, name, and — the point of the change —
        // the component-kind sigil, so a pattern row states that it is a pattern (ikmdev/komet#882,
        // #883). The badge resolves all three from the nid and the view; the hand-rolled
        // identicon + label this replaces asked for none of it, which is why no P ever appeared.
        // It carries its own identity tooltip, so the separate name tooltip is gone with it.
        KonceptBadge patternBadge = new KonceptBadge(patternFacade.nid(), vProperties);
        // The pattern navigator's own name resolution, not the badge's default: a pattern with
        // neither a regular description nor an FQN says so, where the badge alone would fall back
        // to the raw nid and the row would read "-2147477853".
        patternBadge.setConceptName(
                ViewCalculatorUtils.retrieveDisplayName((PatternFacade) patternFacade, vProperties));
        // The browser lists patterns and nothing else, so the P sigil would only repeat the column's
        // title; the badge still drags with it, into surfaces that mix kinds.
        patternBadge.setKindSigilShown(false);
        // The identicon follows the side panel's setting, for as long as the row is shown.
        patternBadge.showIdenticonProperty().bind(
                KonceptGlyphSettings.showSidePanelIdenticons().when(KonceptGlyphSettings.liveFor(patternBadge)));
        // As in the concept navigator: in full colour on the hovered card and on the clicked one,
        // which a click on its title row focuses, and muted on the others.
        semanticElementHBox.setOnMousePressed(_ -> mainVBox.requestFocus());
        patternBadge.identiconMutedProperty().bind(
                patternEntryHBox.hoverProperty().or(mainVBox.focusedProperty()).not());
        // Sized to this row rather than the badge's inline default, which is scaled for sitting
        // beside body text and renders far too small in a navigation list. The badge sets its
        // fonts in code, so the stylesheet's root size cannot reach it: the row follows the text
        // size setting itself, for as long as it is on a scene.
        KometSettings settings = KometSettings.get();
        Runnable sizeToTextSize = () ->
                patternBadge.setAmbientFontSize(PATTERN_ROW_FONT_EM * settings.getTextSize().fontSize());
        sizeToTextSize.run();
        patternBadge.sceneProperty().subscribe(scene -> {
            if (textSizeSubscription != null) {
                textSizeSubscription.unsubscribe();
                textSizeSubscription = null;
            }
            if (scene != null) {
                textSizeSubscription = settings.textSizeProperty().subscribe(sizeToTextSize);
            }
        });
        // The pill hugs its content — sigil, identicon, name — exactly like the inline chips,
        // instead of stretching to the row card (the badge's default max sizes are MAX_VALUE, and
        // an HBox fills its children's height). The white card supplies the margins above and
        // below, so a navigator row presents a koncept the same way every other surface does.
        patternBadge.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        patternBadgeBox.setAlignment(Pos.CENTER_LEFT);
        patternBadgeBox.getChildren().setAll(patternBadge);

        // add listener for double click to open the KL-driven general-purpose pattern window;
        // alt + double click summons the classic pattern window into the journal view instead
        patternEntryHBox.setOnMouseClicked(mouseEvent -> {
            if (mouseEvent.getButton().equals(MouseButton.PRIMARY)) {
                if (mouseEvent.getClickCount() == 2) {
                    if (mouseEvent.isAltDown()) {
                        ViewProperties viewProperties = instancesViewModel.getPropertyValue(VIEW_PROPERTIES);
                        var newViewProperties = viewProperties.parentView().makeOverridableViewProperties("PatternNavEntryController.initialize.patternEntryHBoxOnMouseClicked");

                        EvtBusFactory.getDefaultEvtBus().publish(instancesViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC),
                                new MakePatternWindowEvent(this,
                                        MakePatternWindowEvent.OPEN_PATTERN, instancesViewModel.getPropertyValue(PATTERN_FACADE), newViewProperties));
                        return;
                    }
                    EvtBusFactory.getDefaultEvtBus().publish(instancesViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC),
                            new MakeKLWindowEvent(this, MakeKLWindowEvent.OPEN_STANDARD_WINDOW,
                                    instancesViewModel.getPropertyValue(PATTERN_FACADE), StandardEditorWindows.PATTERN_WINDOW));
                }
            }
        });
        setupListView();
    }

    @SuppressWarnings("removal")
    private void setupListView() {

        patternInstancesListView.setFixedCellSize(LIST_VIEW_CELL_SIZE);
        patternInstancesListView.itemsProperty().addListener(observable -> updateListViewPrefHeight());
        patternInstancesListView.setOnMouseClicked(mouseEvent -> {
            // double click opens the standard KL Semantic window; alt + double click opens the
            // classic Semantic window instead
            if (mouseEvent.getButton().equals(MouseButton.PRIMARY)) {
                if (mouseEvent.getClickCount() == 2) {
                    if (patternInstancesListView.getSelectionModel().getSelectedItem() instanceof Long nid) {
                        ViewProperties viewProperties = instancesViewModel.getPropertyValue(VIEW_PROPERTIES);
                        var newViewProperties = viewProperties.parentView().makeOverridableViewProperties("PatternNavEntryController.initialize.patternInstancesListViewOnMouseClicked");

                        EntityFacade semanticChronology = EntityHandle.get(nid).expectEntity();
                        if (mouseEvent.isAltDown()) {
                            EvtBusFactory.getDefaultEvtBus().publish(instancesViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC),
                                    new MakeConceptWindowEvent(this,
                                            MakeConceptWindowEvent.OPEN_ENTITY_COMPONENT, semanticChronology));
                            return;
                        }
                        EvtBusFactory.getDefaultEvtBus().publish(instancesViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC),
                                new MakeGenEditingWindowEvent(this,
                                        MakeGenEditingWindowEvent.OPEN_GEN_EDIT, semanticChronology, newViewProperties));
                    }
                }
            }
        });

        ViewProperties viewProperties = instancesViewModel.getPropertyValue(VIEW_PROPERTIES);

        // generate the display name in the format of "Reference Component in Pattern"
        // TODO: This is a candidate for a general purpose description function, rather than a one-off in this class.
        Function<Long, String> fetchDescriptionFunction = ViewCalculatorUtils.getFetchSemanticDescriptionFunction(viewProperties);

        // set the cell factory for each pattern's instance list
        patternInstancesListView.setCellFactory(_ -> new PatternSemanticListCell(fetchDescriptionFunction, viewProperties));

        // The instances reach the list only when its pane is first expanded. A collapsed TitledPane
        // still builds its ListView's cells on first show, and every cell resolves a description on
        // the FX thread and requests an identicon; across every pattern in the navigator that was
        // thousands of rows nobody could see, and the Patterns pill stalled on exactly that. With no
        // items, a collapsed list has no cells and costs nothing until someone opens it.
        Platform.runLater(() -> {
            ObservableList<Object> items = instancesViewModel.getObservableList(INSTANCES);
            if (items.isEmpty()) {
                instancesTitledPane.setVisible(false);
                instancesTitledPane.setManaged(false);
                return;
            }
            if (filtered) {
                // A reference-component filter already handed the list its items (setReferenceComponentFilter).
                return;
            }
            instancesOnFirstExpand = instancesTitledPane.expandedProperty().subscribe(expanded -> {
                if (expanded) {
                    patternInstancesListView.setItems(items);
                    instancesOnFirstExpand.unsubscribe();
                    instancesOnFirstExpand = null;
                }
            });
        });
    }

    /**
     * Narrows the SEMANTIC ELEMENTS list to the pattern's instances that reference the component —
     * the first {@value #MAX_FILTERED_INSTANCES} — expanding the pane to show them with their count,
     * or, when there are none, collapsing it and marking the entry {@code :no-match}. A null
     * component lifts the filter: the full list comes back, and the pane goes back to how it was
     * before the first filter.
     */
    public void setReferenceComponentFilter(EntityFacade component) {
        if (component == null) {
            if (filtered) {
                filtered = false;
                filterMatches = false;
                patternEntryHBox.pseudoClassStateChanged(NO_MATCH, false);
                instancesTitledPane.setGraphic(null);
                patternInstancesListView.setItems(instancesViewModel.getObservableList(INSTANCES));
                instancesTitledPane.setExpanded(expandedBeforeFilter);
            }
            return;
        }
        if (!filtered) {
            filtered = true;
            expandedBeforeFilter = instancesTitledPane.isExpanded();
            // The list is handed its items here, so the first expansion no longer has to.
            if (instancesOnFirstExpand != null) {
                instancesOnFirstExpand.unsubscribe();
                instancesOnFirstExpand = null;
            }
        }
        ObservableList<Object> matches = FXCollections.observableArrayList();
        EntityService.get().semanticsForComponentOfPattern(component.nid(), patternFacade.nid())
                .limit(MAX_FILTERED_INSTANCES)
                .forEach(semantic -> matches.add(semantic.nid()));
        filterMatches = !matches.isEmpty();
        patternEntryHBox.pseudoClassStateChanged(NO_MATCH, !filterMatches);
        patternInstancesListView.setItems(matches);
        filterMatchCount.setText(NumberFormat.getIntegerInstance().format(matches.size()));
        filterMatchCount.getStyleClass().setAll("semantic-elements-count");
        instancesTitledPane.setContentDisplay(ContentDisplay.RIGHT);
        instancesTitledPane.setGraphic(filterMatches ? filterMatchCount : null);
        instancesTitledPane.setExpanded(filterMatches);
    }

    /** Whether the reference-component filter on the entry kept any instance. */
    public boolean hasFilterMatches() {
        return filterMatches;
    }

    private void updateListViewPrefHeight() {
        int itemsNumber = patternInstancesListView.getItems().size();
        // The rows plus the list's own insets, so the list is exactly as tall as its content: any
        // slack shows as a blank band, and any shortfall as a scrollbar.
        double newPrefHeight = itemsNumber * LIST_VIEW_CELL_SIZE
                + patternInstancesListView.snappedTopInset() + patternInstancesListView.snappedBottomInset();
        double maxHeight = patternInstancesListView.getMaxHeight();

        patternInstancesListView.setPrefHeight(Math.min(newPrefHeight, maxHeight));
    }

}
