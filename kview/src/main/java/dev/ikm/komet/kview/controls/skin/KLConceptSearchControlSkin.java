package dev.ikm.komet.kview.controls.skin;

import dev.ikm.komet.framework.search.HighlightedSegments;
import dev.ikm.komet.kview.controls.GraphFilterOptionsNavigator;
import dev.ikm.komet.kview.controls.InvertedTree;
import dev.ikm.komet.kview.controls.KLConceptSearchControl;
import dev.ikm.komet.layout.controls.FilterOptionsPopup;
import dev.ikm.komet.layout.controls.IconRegion;
import dev.ikm.komet.navigator.graph.Navigator;
import dev.ikm.tinkar.terms.ConceptFacade;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.ListChangeListener;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Path;
import javafx.scene.text.Text;
import javafx.util.Duration;
import javafx.util.Subscription;

import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * <p>Custom skin implementation for the {@link KLConceptSearchControl}.
 * <p>This implementation takes care of adding a {@link TextField} as a search field for the user,
 * with a clear button in it, a filter button and results area to display a
 * {@link ListView< KLConceptSearchControl.SearchResult>} with the
 * search results, with a limited height. This area is only shown when the search field contains some text,
 * the user has pressed ENTER and a search engine has performed a certain search, setting the results in
 * the {@link KLConceptSearchControl#resultsProperty()}.
 */
public class KLConceptSearchControlSkin extends SkinBase<KLConceptSearchControl> {

    /** Row height until the stylesheet's {@code -fx-fixed-cell-size} has been applied. */
    private static final double SEARCH_RESULT_HEIGHT = 43; // 38 + 5
    /** The rows shown whole; when there are more results, half of the next row shows under them. */
    private static final int MAX_WHOLE_ROWS = 4;
    private static final PseudoClass FILTER_SET = PseudoClass.getPseudoClass("filter-set");
    private static final PseudoClass FILTER_SHOWING = PseudoClass.getPseudoClass("filter-showing");
    private static final PseudoClass HAS_TEXT = PseudoClass.getPseudoClass("has-text");

    private final TextField textField;
    private final StackPane searchPane;
    private final StackPane closePane;
    private final StackPane filterPane;
    private Subscription subscription;

    private final ListView<KLConceptSearchControl.SearchResult> resultsPane;
    private final Label countLabel = new Label();
    /** The panel the count and the rows sit in, in a holder whose padding is the gap under the field. */
    private final Region resultsPanel = new Region();
    private final StackPane resultsPanelHolder = new StackPane(resultsPanel);
    private final NumberFormat countFormat = NumberFormat.getIntegerInstance();
    private final FilterOptionsPopup filterOptionsPopup;

    /**
     * <p>Creates a {@link KLConceptSearchControlSkin} instance.
     * <p>Create the {@link ListView< KLConceptSearchControl.SearchResult>} instance, and
     * provide a custom cell factory that uses a {@link SearchResultBox} instance for the graphic node.
     * <p>The list height is limited, and up until 4 search results will be visible.
     * <p>Adds bindings and listeners to perform the necessary actions based on the {@link KLConceptSearchControl}
     * properties.
     * @param control The control that this skin should be installed onto
     */
    public KLConceptSearchControlSkin(KLConceptSearchControl control) {
        super(control);
        ResourceBundle resources = ResourceBundle.getBundle("dev.ikm.komet.kview.controls.search-control");

        resultsPane = new ListView<>();
        resultsPane.getStyleClass().add("search-results-list-view");

        Label placeholder = new Label();
        placeholder.getStyleClass().add("placeholder-label");
        placeholder.textProperty().bind(Bindings.createStringBinding(() -> {
            if (control.getResultsPlaceholder() != null) {
                return control.getResultsPlaceholder();
            }
            return resources.getString("no.results.found.text");
        },  control.resultsPlaceholderProperty()));
        resultsPane.setPlaceholder(placeholder);

        resultsPane.setCellFactory(_ -> new ListCell<>() {
            private final SearchResultBox searchResult;
            {
                searchResult = new SearchResultBox(control);
                setText(null);
                getStyleClass().add("search-result-cell");
            }

            @Override
            public void updateIndex(int newIndex) {
                super.updateIndex(newIndex);
                if (newIndex == -1) {
                    searchResult.cleanup();
                }
            }

            @Override
            protected void updateItem(KLConceptSearchControl.SearchResult item, boolean empty) {
                super.updateItem(item, empty);
                if (item != null && !empty) {
                    searchResult.setSearchResult(item);
                    setGraphic(searchResult);
                } else {
                    setGraphic(null);
                }
            }
        });
        resultsPane.managedProperty().bind(resultsPane.visibleProperty());
        resultsPane.setVisible(false);
        resultsPane.setItems(control.resultsProperty());
        control.resultsProperty().addListener((ListChangeListener<KLConceptSearchControl.SearchResult>) _ -> sizeResultsPane());

        // The count and the rows sit in a panel, which sets them apart from the filter bar and the tree.
        resultsPanel.getStyleClass().add("search-results-panel");
        resultsPanelHolder.getStyleClass().add("search-results-panel-holder");
        resultsPanelHolder.visibleProperty().bind(resultsPane.visibleProperty());
        resultsPanelHolder.managedProperty().bind(resultsPanelHolder.visibleProperty());

        // How many results there are, as the header of the panel: it shows only the first few of them.
        countLabel.getStyleClass().add("search-results-count");
        countLabel.managedProperty().bind(countLabel.visibleProperty());
        Runnable showCount = () -> {
            int count = control.resultsProperty().size();
            countLabel.setText(count == 1 ? resources.getString("results.count.one")
                    : MessageFormat.format(resources.getString("results.count"), countFormat.format(count)));
            countLabel.setVisible(resultsPane.isVisible() && count > 0);
            control.requestLayout();
        };
        control.resultsProperty().subscribe(showCount);
        resultsPane.visibleProperty().subscribe(showCount);
        showCount.run();

        // The row height and the gap above the rows are em values in the stylesheet, so they
        // follow the text size; re-measure whenever a CSS pass changes either.
        resultsPane.fixedCellSizeProperty().subscribe(this::sizeResultsPane);
        resultsPane.paddingProperty().subscribe(this::sizeResultsPane);
        sizeResultsPane();

        textField = new TextField();
        searchPane = new StackPane(new IconRegion("icon", "search"));
        searchPane.getStyleClass().add("region");

        closePane = new StackPane(new IconRegion("icon", "close"));
        closePane.getStyleClass().add("region");
        closePane.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                if (control.getOnClearSearch() != null) {
                    control.getOnClearSearch().handle(new ActionEvent());
                }
                control.setActiveSearchQuery("");
                textField.clear();
                resultsPane.getItems().clear();
                resultsPane.setVisible(false);
            }
        });

        subscription = Subscription.EMPTY;

        filterOptionsPopup = new FilterOptionsPopup(FilterOptionsPopup.FILTER_TYPE.NAVIGATOR, control.getViewProperties().parentView());

        subscription = subscription.and(control.navigatorProperty().subscribe(nav ->
                filterOptionsPopup.setNavigator(nav == null ? null : new GraphFilterOptionsNavigator(nav))));
        filterOptionsPopup.containerProperty().bind(control.containerProperty());
        filterOptionsPopup.containerProperty().subscribe(container -> {
            if (container == null) {
                container = getSkinnable().getParent();
            }
            if (container instanceof Region region) {
                subscription = subscription.and(
                        region.heightProperty().subscribe(h -> filterOptionsPopup.setStyle("-popup-pref-height: " + h)));
            }
        });
        filterPane = new StackPane(new IconRegion("icon", "filter"), new IconRegion("icon", "filter-dot"), new IconRegion("icon", "dot"));
        filterPane.getStyleClass().add("filter-region");
        filterPane.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                if (filterOptionsPopup.isShowing()) {
                    e.consume();
                    filterOptionsPopup.hide();
                } else {
                    Node container = control.getContainer() != null ? control.getContainer() : control.getParent();
                    Bounds containerBounds = container.localToScreen(container.getLayoutBounds());
                    Bounds controlBounds = control.localToScreen(control.getLayoutBounds());
                    filterOptionsPopup.show(control.getScene().getWindow(), controlBounds.getMaxX(), containerBounds.getMinY());
                }
            }
        });
        subscription = subscription.and(filterOptionsPopup.showingProperty().subscribe(showing -> {
            filterPane.pseudoClassStateChanged(FILTER_SHOWING, showing);
            if (!showing && control.getOnFilterAction() != null) {
                control.getOnFilterAction().handle(new ActionEvent());
            }
        }));
        subscription = subscription.and(control.filterSetProperty().subscribe(isSet ->
                filterPane.pseudoClassStateChanged(FILTER_SET, isSet)));
        subscription = subscription.and(filterOptionsPopup.defaultOptionsSetProperty()
                .subscribe(isDefault -> control.setFilterSet(!isDefault)));

        getChildren().addAll(textField, searchPane, closePane, filterPane, resultsPanelHolder, countLabel, resultsPane);

        textField.textProperty().bindBidirectional(control.textProperty());
        // A control with no prompt of its own shows the default one. The default is not written into the
        // control's property, which its owner may have bound.
        textField.promptTextProperty().bind(control.promptTextProperty().orElse(resources.getString("prompt.text")));
        closePane.visibleProperty().bind(textField.textProperty().isNotEmpty());
        closePane.managedProperty().bind(closePane.visibleProperty());
        // A field that holds text is tinted, so a search that narrows what shows under it is seen to be on.
        subscription = subscription.and(textField.textProperty().subscribe(text ->
                textField.pseudoClassStateChanged(HAS_TEXT, text != null && !text.isEmpty())));

        textField.setOnAction(_ -> {
            control.resultsProperty().clear();
            if (textField.getText() == null || textField.getText().isEmpty()) {
                return;
            }
            if (control.getOnAction() != null) {
                control.getOnAction().handle(new ActionEvent());
            }
            resultsPane.setVisible(true);
            control.requestLayout();
        });

        // Clicking anywhere outside the control, hides the resultsPane
        EventHandler<MouseEvent> eventFilter = e -> {
            Point2D point2D = new Point2D(e.getSceneX(), e.getSceneY());
            if (resultsPane.isVisible() && !control.contains(control.sceneToLocal(point2D))) {
                resultsPane.setVisible(false);
            }
        };
        // install/uninstall event filter to the scene that holds the control
        subscription = subscription.and(resultsPane.visibleProperty().subscribe((_, b) -> {
            Scene scene = control.getScene();
            if (scene != null) {
                if (b) {
                    scene.addEventFilter(MouseEvent.MOUSE_CLICKED, eventFilter);
                } else {
                    scene.removeEventFilter(MouseEvent.MOUSE_CLICKED, eventFilter);
                }
            }
        }));
        // when clicking inside the textField, show resultsPane
        textField.addEventHandler(MouseEvent.MOUSE_CLICKED, _ -> {
            if (!resultsPane.getItems().isEmpty() && !resultsPane.isVisible()) {
                resultsPane.setVisible(true);
            }
        });

        subscription = subscription.and((control.viewPropertiesProperty().subscribe(view -> {
            if (view != null) {
                // Subscribe default F.O. to this nodeView, so changes from its menu are propagated to default F.O.
                // Typically, changes to nodeView can come from parentView, if the coordinate has no overrides
                filterOptionsPopup.getFilterOptionsUtils().subscribeFilterOptionsToView(
                        filterOptionsPopup.getInheritedFilterOptions(), view.nodeView());
            }
        })));

        // Subscribe nodeView to F.O., so changes from the F.O. popup are propagated to this nodeView
        filterOptionsPopup.filterOptionsProperty().subscribe((oldFilterOptions, filterOptions) -> {
            if (oldFilterOptions != null) {
                filterOptionsPopup.getFilterOptionsUtils().unsubscribeNodeFilterOptions();
            }
            if (filterOptions != null) {
                filterOptionsPopup.getFilterOptionsUtils().subscribeViewToFilterOptions(filterOptions, control.getViewProperties().nodeView());
            }
        });
    }

    /** {@inheritDoc} **/
    @Override
    public void dispose() {
        if (subscription != null) {
            subscription.unsubscribe();
        }
        textField.textProperty().unbind();
        textField.promptTextProperty().unbind();
        textField.onActionProperty().unbind();
        closePane.visibleProperty().unbind();
        closePane.managedProperty().unbind();
        filterOptionsPopup.containerProperty().unbind();
        filterOptionsPopup.getFilterOptionsUtils().unsubscribeNodeFilterOptions();
        super.dispose();
    }

    /**
     * {@inheritDoc}
     * The room for the three glyphs inside the field. Without this the default is taken from where
     * the children sit now, and the glyphs at the right edge make that nearly the current width, so
     * the control would lag behind a container that is getting narrower.
     */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset, double bottomInset, double leftInset) {
        return leftInset + 7 + snapSizeX(searchPane.prefWidth(height)) + snapSizeX(closePane.prefWidth(height)) + 4
                + snapSizeX(filterPane.prefWidth(height)) + 5 + rightInset;
    }

    /** {@inheritDoc} **/
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset, double bottomInset, double leftInset) {
        return computePrefHeight(width, topInset, rightInset, bottomInset, leftInset);
    }

    /** {@inheritDoc} **/
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset, double bottomInset, double leftInset) {
        double prefHeight = textField.prefHeight(width) + snappedTopInset() + snappedBottomInset();
        if (countLabel.isVisible()) {
            prefHeight += snapSizeY(countLabel.prefHeight(width));
        }
        if (resultsPane.isVisible()) {
            prefHeight += resultsPanelHolder.snappedTopInset() + resultsPane.prefHeight(width);
        }
        return prefHeight;
    }

    /**
     * Up to four result rows, each at the stylesheet's fixed cell size, plus the list's own padding
     * (the room it keeps inside the panel). More than four results show four rows and
     * half of the fifth, so the list is seen to go on.
     */
    private void sizeResultsPane() {
        int itemCount = resultsPane.getItems().size();
        double rows = itemCount > MAX_WHOLE_ROWS ? MAX_WHOLE_ROWS + 0.5 : Math.max(1, itemCount);
        resultsPane.setPrefHeight(Math.ceil(rows * getRowHeight())
                + resultsPane.snappedTopInset() + resultsPane.snappedBottomInset());
    }

    private double getRowHeight() {
        return resultsPane.getFixedCellSize() > 0 ? resultsPane.getFixedCellSize() : SEARCH_RESULT_HEIGHT;
    }

    /** {@inheritDoc} **/
    @Override
    protected double computeMaxHeight(double width, double topInset, double rightInset, double bottomInset, double leftInset) {
        return computePrefHeight(width, topInset, rightInset, bottomInset, leftInset);
    }

    /** {@inheritDoc} **/
    @Override
    protected void layoutChildren(double contentX, double contentY, double contentWidth, double contentHeight) {
        double x = snapPositionX(contentX);
        double y = snapPositionY(contentY);
        double searchPaneWidth = snapSizeX(searchPane.prefWidth(contentHeight));
        double closePaneWidth = snapSizeX(closePane.prefWidth(contentHeight));
        double filterPaneWidth = snapSizeX(filterPane.prefWidth(contentHeight));
        // The field takes the whole width: the view-options glyph sits inside it at the right, the clear
        // cross just left of the glyph.
        double textFieldWidth = contentWidth;
        double textFieldHeight = snapSizeY(textField.prefHeight(textFieldWidth));
        textField.resizeRelocate(x, y, textFieldWidth, textFieldHeight);

        double searchHeight = snapSizeY(searchPane.prefHeight(searchPaneWidth));
        searchPane.resizeRelocate(x + 7, y + (textFieldHeight - searchHeight) / 2,
                searchPaneWidth, searchHeight);

        double closeHeight = snapSizeY(closePane.prefHeight(searchPaneWidth));
        closePane.resizeRelocate(x + textFieldWidth - 5 - filterPaneWidth - 4 - closePaneWidth, y + (textFieldHeight - closeHeight) / 2,
                closePaneWidth, closeHeight);

        double filterHeight = snapSizeY(filterPane.prefHeight(filterPaneWidth));
        filterPane.resizeRelocate(x + textFieldWidth - 5 - filterPaneWidth, y + (textFieldHeight - filterHeight) / 2,
                filterPaneWidth, filterHeight);

        if (resultsPane.isVisible()) {
            double panelY = y + textFieldHeight;
            double panelGap = resultsPanelHolder.snappedTopInset();
            double countHeight = 0;
            if (countLabel.isVisible()) {
                countHeight = snapSizeY(countLabel.prefHeight(contentWidth));
                countLabel.resizeRelocate(x, panelY + panelGap, contentWidth, countHeight);
            }
            double resultsHeight = snapSizeY(resultsPane.prefHeight(contentWidth));
            resultsPane.resizeRelocate(x, panelY + panelGap + countHeight, contentWidth, resultsHeight);
            resultsPanelHolder.resizeRelocate(x, panelY, contentWidth, panelGap + countHeight + resultsHeight);
        }
    }

    /**
     * <p>Custom implementation of a {@link Pane} layout, to render the content of a
     * {@link KLConceptSearchControl.SearchResult}.
     * <p>This can be used to render search results in a {@link ListView} control.
     */
    static class SearchResultBox extends Pane {

        private static final PseudoClass LONG_HOVER_PSEUDO_CLASS = PseudoClass.getPseudoClass("long-hover");

        private final Label parentDescriptionLabel;
        private final Label descriptionLabel;
        private final KLConceptSearchControl searchControl;
        private final Navigator navigator;
        private Text actualDescriptionText;
        private PauseTransition hoverTransition;
        private Subscription subscription;
        private KLConceptSearchControl.SearchResult searchResult;
        private final StringProperty actualTextProperty;

        /**
         * <p>Creates an instance of a {@link SearchResultBox}.
         * <p>A {@link Label} node is used on top with the {@link ConceptFacade#description()} of the parent concept.
         * <p>A {@link Label} node is used below with the {@link ConceptFacade#description()} of the concept found in
         * the search, highlighting the occurrences of the {@link KLConceptSearchControl#textProperty()}.
         * @param searchControl the {@link KLConceptSearchControl} with a {@link ListView} control, that
         *                      will use this box as graphic node for its cells.
         */
        public SearchResultBox(KLConceptSearchControl searchControl) {
            this.searchControl = searchControl;
            this.navigator = searchControl.getNavigator();
            subscription = Subscription.EMPTY;

            parentDescriptionLabel = new Label();
            parentDescriptionLabel.getStyleClass().add("parent-description-label");

            IconRegion iconRegion = new IconRegion("icon", "curve");
            StackPane stackPane = new StackPane(iconRegion);
            stackPane.getStyleClass().add("region");
            actualTextProperty = new SimpleStringProperty();
            descriptionLabel = new Label(null, stackPane) {
                @Override
                protected Skin<?> createDefaultSkin() {
                    Skin<?> defaultSkin = super.createDefaultSkin();
                    actualDescriptionText = getChildren().stream()
                            .filter(Text.class::isInstance)
                            .map(Text.class::cast)
                            .findFirst()
                            .orElseThrow();
                    actualTextProperty.bind(actualDescriptionText.textProperty());
                    return defaultSkin;
                }
            };
            descriptionLabel.contentDisplayProperty().bind(Bindings.when(parentDescriptionLabel.textProperty().isNotEmpty())
                    .then(ContentDisplay.LEFT).otherwise(ContentDisplay.TEXT_ONLY));
            descriptionLabel.getStyleClass().add("description-label");

            getChildren().addAll(parentDescriptionLabel, descriptionLabel);

            getStyleClass().add("search-result");
            getStylesheets().add(KLConceptSearchControl.class.getResource("search-control.css").toExternalForm());
        }

        /**
         * <p>Update the content of this {@link SearchResultBox} with a new
         * {@link KLConceptSearchControl.SearchResult}
         * @param result a {@link KLConceptSearchControl.SearchResult}
         */
        void setSearchResult(KLConceptSearchControl.SearchResult result) {
            cleanup();
            this.searchResult = result;
            parentDescriptionLabel.setText(result.parentConcept() != null ?
                    getDescription(result.parentConcept().nid()) : null);
            descriptionLabel.setText(getDescription(result.concept().nid()));
            subscription = subscription.and(searchControl.activeSearchQueryProperty().subscribe(q -> {
                Platform.runLater(this::addHighlightPaths);
            }));
            subscription = subscription.and(actualTextProperty.subscribe(text -> {
                Platform.runLater(this::addHighlightPaths);
                if (text != null && !text.isEmpty() && descriptionLabel.getText() != null && !text.equals(descriptionLabel.getText())) {
                    descriptionLabel.setTooltip(new Tooltip(descriptionLabel.getText()));
                }
            }));
            subscription = subscription.and(hoverProperty().subscribe(h -> {
                if (h) {
                    hoverTransition = new PauseTransition(new Duration(searchControl.getActivation()));
                    hoverTransition.setOnFinished(_ -> {
                        pseudoClassStateChanged(LONG_HOVER_PSEUDO_CLASS, true);
                        if (searchControl.getOnLongHover() != null) {
                            searchControl.getOnLongHover().accept(new InvertedTree.ConceptItem(
                                    searchResult.parentConcept().nid(),
                                    searchResult.concept().nid(),
                                    searchResult.parentConcept().description()));
                        }
                    });
                    hoverTransition.playFromStart();
                } else if (hoverTransition != null) {
                    pseudoClassStateChanged(LONG_HOVER_PSEUDO_CLASS, false);
                    hoverTransition.stop();
                }
            }));
            setOnMouseClicked(_ -> {
                // A click before the long hover is due cancels it: its highlight would undo what the click does.
                if (hoverTransition != null) {
                    hoverTransition.stop();
                }
                if (searchControl.getOnSearchResultClick() != null) {
                    searchControl.getOnSearchResultClick().accept(new InvertedTree.ConceptItem(
                            searchResult.parentConcept().nid(),
                            searchResult.concept().nid(),
                            searchResult.parentConcept().description()));
                }
                searchControl.getChildrenUnmodifiable().stream()
                        .filter(ListView.class::isInstance)
                        .findFirst()
                        .ifPresent(n -> n.setVisible(false));
            });
        }

        /**
         * Since this {@link SearchResultBox} is reused in the cells of a listView, before a new
         * {@link KLConceptSearchControl.SearchResult} is set, this method performs
         * necessary clean up operations.
         */
        void cleanup() {
            pseudoClassStateChanged(LONG_HOVER_PSEUDO_CLASS, false);
            if (subscription != null) {
                subscription.unsubscribe();
            }
            if (hoverTransition != null) {
                hoverTransition.stop();
                hoverTransition = null;
            }
            descriptionLabel.setTooltip(null);
        }

        /** {@inheritDoc} **/
        @Override
        protected void layoutChildren() {
            super.layoutChildren();
            double maxWidth = getWidth() - snappedLeftInset() - snappedRightInset();
            double parentWidth = snapSizeX(Math.min(parentDescriptionLabel.prefWidth(getHeight()), maxWidth));
            parentDescriptionLabel.resizeRelocate(snappedLeftInset(), snappedTopInset(), parentWidth, parentDescriptionLabel.prefHeight(parentWidth));
            double conceptWidth = snapSizeX(Math.min(descriptionLabel.prefWidth(getHeight()), maxWidth));
            descriptionLabel.resizeRelocate(snappedLeftInset(), snappedTopInset() + parentDescriptionLabel.getHeight() + 1, conceptWidth, descriptionLabel.prefHeight(conceptWidth));
        }

        /**
         * Find and add the background {@link Path} nodes to this {@link SearchResultBox}, highlighting
         * the occurrences of the {@link KLConceptSearchControl#textProperty()} in the
         * {@link ConceptFacade#description()}.
         */
        private void addHighlightPaths() {
            getChildren().removeIf(Path.class::isInstance);
            String text = actualTextProperty.get();
            if (text == null || text.isEmpty()) {
                return;
            }
            String query = searchControl.getActiveSearchQuery();
            if (query == null || query.isEmpty()) {
                return;
            }
            try {
                String highlights = navigator.getViewCalculator().highlight(query, descriptionLabel.getText());
                List<HighlightedSegments.Segment> highlightedSegments = HighlightedSegments.parse(highlights);
                AtomicInteger position = new AtomicInteger();
                highlightedSegments.forEach(segment -> {
                    int start = position.getAndAdd(segment.text().length());
                    if (segment.matched()) {
                        int end = position.get();
                        addBackgroundPath(start, Math.min(end, text.length()));
                    }
                });
            } catch (Exception _) {
                // Ignore Exception and don't highlight
            }
        }

        /**
         * Uses the {@link Text#rangeShape(int, int)} API to get a {@link Path} that
         * can be filled to define the background of a given segment of a {@link Label},
         * simulating a highlighting effect.
         */
        private void addBackgroundPath(int start, int end) {
            final Path path = new Path(actualDescriptionText.rangeShape(start, end));
            path.getStyleClass().add("highlight-path");
            Bounds bounds = actualDescriptionText.getLayoutBounds();
            double graphicWidth = descriptionLabel.getContentDisplay() == ContentDisplay.TEXT_ONLY ? 0 :
                    descriptionLabel.getGraphic().getLayoutBounds().getWidth();
            path.setLayoutX(descriptionLabel.getLayoutX() + graphicWidth - bounds.getMinX());
            path.setLayoutY(descriptionLabel.getLayoutY() - bounds.getMinY());
            path.toBack();
            getChildren().addFirst(path);
        }

        /**
         * return the description of a nid
         * @param nid the nid of the concept
         * @return a string
         */
        private String getDescription(long nid) {
            return navigator.getViewCalculator().getDescriptionTextOrNid(nid);
        }
    }
}
