package dev.ikm.komet.kview.controls;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.css.PseudoClass;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.Group;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;

import java.util.ResourceBundle;

/**
 * The "Show" filter of the concept navigator, between the search box and the tree, in two rows.
 * <p>
 * The first row is the filter bar, as wide and as tall as the search box over it: it names the
 * filter narrowing the tree ("All concepts" when there is none) and opens the picker that sets it,
 * and while a filter is set it is green and ends in a cross that clears the filter. It has the
 * row to itself so the name of the filter has the whole width before it is cut short.
 * <p>
 * The second row holds what goes with the tree: while a filter is set, a Tree | List switch,
 * which asks for the matching concepts as a flat list in place of the tree, and beside it the
 * number of concepts that match, the same place for the tree and for the list. At its right end
 * is the Follow window switch, which is not about the filter: it asks for the tree to go to the
 * concept of the journal's focused window. It leaves the row while the list is shown. The row
 * keeps its height whatever it holds, so nothing under it moves when a filter is set or cleared.
 * <p>
 * The rows only present: what the filter is, how many concepts match and what a click does are
 * set by whoever owns them.
 */
public class ConceptFilterBar extends VBox {

    private static final PseudoClass SET_PSEUDO_CLASS = PseudoClass.getPseudoClass("set");
    private static final PseudoClass OPEN_PSEUDO_CLASS = PseudoClass.getPseudoClass("open");
    private static final PseudoClass CHOSEN_PSEUDO_CLASS = PseudoClass.getPseudoClass("chosen");

    private final ResourceBundle resources = ResourceBundle.getBundle("dev.ikm.komet.kview.controls.concept-filter");
    private final HBox pill = new HBox();
    private final Label pillLabel = new Label();
    private final Region chevron = new Region();
    private final StackPane clearPane = new StackPane();
    private final HBox viewSwitch = new HBox();
    private final Label countLabel = new Label();
    private final ToggleButton followSwitch = new ToggleButton();

    /***************************************************************************
     *                                                                         *
     * Constructors                                                            *
     *                                                                         *
     **************************************************************************/

    public ConceptFilterBar() {
        Region funnel = new Region();
        funnel.getStyleClass().addAll("filter-icon", "funnel");
        pillLabel.getStyleClass().add("filter-pill-label");
        // The name takes the room between the funnel and the chevron or cross, which stay at the bar's ends.
        pillLabel.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(pillLabel, Priority.ALWAYS);
        chevron.getStyleClass().addAll("filter-icon", "chevron");
        Region cross = new Region();
        cross.getStyleClass().addAll("filter-icon", "cross");
        clearPane.getChildren().add(cross);
        clearPane.getStyleClass().add("filter-clear");
        clearPane.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && getOnClearAction() != null) {
                getOnClearAction().run();
            }
            event.consume();
        });
        pill.getChildren().addAll(funnel, pillLabel, chevron, clearPane);
        pill.getStyleClass().add("filter-pill");
        pill.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && getOnPillAction() != null) {
                getOnPillAction().run();
            }
        });

        countLabel.getStyleClass().add("filter-count");
        countLabel.setMinWidth(Region.USE_PREF_SIZE);
        // While the concepts are still being counted, a spinner turns before the text that says so.
        BusySpinner countSpinner = new BusySpinner();
        counting.subscribe(busy -> countLabel.setGraphic(busy ? countSpinner : null));

        Button treeOption = new Button(resources.getString("bar.view.tree"));
        treeOption.getStyleClass().setAll("filter-view-option");
        treeOption.setOnAction(_ -> setListShown(false));
        Button listOption = new Button(resources.getString("bar.view.list"));
        listOption.getStyleClass().setAll("filter-view-option", "following");
        listOption.setOnAction(_ -> setListShown(true));
        viewSwitch.getChildren().addAll(treeOption, listOption);
        viewSwitch.getStyleClass().add("filter-view-switch");
        viewSwitch.setMinWidth(Region.USE_PREF_SIZE);
        listShown.subscribe(shown -> {
            treeOption.pseudoClassStateChanged(CHOSEN_PSEUDO_CLASS, !shown);
            listOption.pseudoClassStateChanged(CHOSEN_PSEUDO_CLASS, shown);
            showOptions();
        });

        // The Follow window switch: its caption and a track with a knob, drawn as the windows' Properties switch.
        Rectangle followTrack = new Rectangle(26, 14);
        followTrack.setArcWidth(14);
        followTrack.setArcHeight(14);
        followTrack.getStyleClass().add("follow-switch-track");
        Circle followKnob = new Circle(7, 7, 5);
        followKnob.getStyleClass().add("follow-switch-knob");
        followSwitch.setText(resources.getString("bar.follow"));
        followSwitch.setGraphic(new Group(followTrack, followKnob));
        followSwitch.setContentDisplay(ContentDisplay.RIGHT);
        followSwitch.setMnemonicParsing(false);
        followSwitch.setTooltip(new Tooltip(resources.getString("bar.follow.tooltip")));
        followSwitch.getStyleClass().setAll("follow-switch");
        followSwitch.setMinWidth(Region.USE_PREF_SIZE);
        followSwitch.selectedProperty().bindBidirectional(followWindow);

        // The second row: the switch and the count at its left end, the Follow window switch at its right.
        Region optionsGap = new Region();
        HBox.setHgrow(optionsGap, Priority.ALWAYS);
        HBox options = new HBox(viewSwitch, countLabel, optionsGap, followSwitch);
        options.getStyleClass().add("filter-options");

        getChildren().addAll(pill, options);
        getStyleClass().add("concept-filter-bar");
        getStylesheets().add(ConceptFilterBar.class.getResource("concept-filter.css").toExternalForm());

        filterText.subscribe(this::updatePill);
        pickerShowing.subscribe(showing -> pill.pseudoClassStateChanged(OPEN_PSEUDO_CLASS, showing));
        countLabel.textProperty().bind(countText);
    }

    /***************************************************************************
     *                                                                         *
     * Public API                                                              *
     *                                                                         *
     **************************************************************************/

    /**
     * The filter bar, for placing the picker under it.
     */
    public Region getPill() {
        return pill;
    }

    /***************************************************************************
     *                                                                         *
     * Private Implementation                                                  *
     *                                                                         *
     **************************************************************************/

    /**
     * The switch is on the second row while a filter is set, and the count stays beside it
     * whichever side of it is chosen. The Follow window switch leaves the row while the list is
     * shown: it acts on the tree, which the list stands in for.
     */
    private void showOptions() {
        boolean set = getFilterText() != null;
        viewSwitch.setVisible(set);
        viewSwitch.setManaged(set);
        boolean treeShown = !(set && isListShown());
        followSwitch.setVisible(treeShown);
        followSwitch.setManaged(treeShown);
    }

    /** A set filter swaps the chevron for the cross, turns the bar green and brings the Tree | List switch. */
    private void updatePill(String text) {
        boolean set = text != null;
        showOptions();
        pillLabel.setText(set ? text : resources.getString("bar.all"));
        // A name too long for the whole row is cut short; the tooltip has it whole.
        pillLabel.setTooltip(set ? new Tooltip(text) : null);
        pill.pseudoClassStateChanged(SET_PSEUDO_CLASS, set);
        chevron.setVisible(!set);
        chevron.setManaged(!set);
        clearPane.setVisible(set);
        clearPane.setManaged(set);
    }

    /***************************************************************************
     *                                                                         *
     * Properties                                                              *
     *                                                                         *
     **************************************************************************/

    // -- filterText
    /**
     * The words that name the filter in the pill, or null when the tree is not filtered.
     */
    private final StringProperty filterText = new SimpleStringProperty(this, "filterText");
    public StringProperty filterTextProperty() { return filterText; }
    public String getFilterText() { return filterText.get(); }
    public void setFilterText(String value) { filterText.set(value); }

    // -- countText
    /**
     * The text beside the Tree | List switch: how many concepts match, or that they are being counted.
     */
    private final StringProperty countText = new SimpleStringProperty(this, "countText");
    public StringProperty countTextProperty() { return countText; }
    public String getCountText() { return countText.get(); }
    public void setCountText(String value) { countText.set(value); }

    // -- counting
    /**
     * Whether the count text says that work is under way, the matching concepts still being
     * counted: a spinner turns before it.
     */
    private final BooleanProperty counting = new SimpleBooleanProperty(this, "counting");
    public BooleanProperty countingProperty() { return counting; }
    public boolean isCounting() { return counting.get(); }
    public void setCounting(boolean value) { counting.set(value); }

    // -- listShown
    /**
     * Which side of the Tree | List switch is chosen: true for the list of matching concepts.
     * The switch is on the row only while a filter is set; the choice is kept across filters.
     */
    private final BooleanProperty listShown = new SimpleBooleanProperty(this, "listShown");
    public BooleanProperty listShownProperty() { return listShown; }
    public boolean isListShown() { return listShown.get(); }
    public void setListShown(boolean value) { listShown.set(value); }

    // -- followWindow
    /**
     * Whether the Follow window switch is on: the tree is asked to go to the concept of the journal's
     * focused window each time that window changes. Off by default.
     */
    private final BooleanProperty followWindow = new SimpleBooleanProperty(this, "followWindow");
    public BooleanProperty followWindowProperty() { return followWindow; }
    public boolean isFollowWindow() { return followWindow.get(); }
    public void setFollowWindow(boolean value) { followWindow.set(value); }

    // -- pickerShowing
    /**
     * Whether the picker the pill opens is on screen, which the pill shows as its open state.
     */
    private final BooleanProperty pickerShowing = new SimpleBooleanProperty(this, "pickerShowing");
    public BooleanProperty pickerShowingProperty() { return pickerShowing; }
    public boolean isPickerShowing() { return pickerShowing.get(); }
    public void setPickerShowing(boolean value) { pickerShowing.set(value); }

    // -- onPillAction
    /**
     * What a click on the pill does.
     */
    private final ObjectProperty<Runnable> onPillAction = new SimpleObjectProperty<>(this, "onPillAction");
    public ObjectProperty<Runnable> onPillActionProperty() { return onPillAction; }
    public Runnable getOnPillAction() { return onPillAction.get(); }
    public void setOnPillAction(Runnable value) { onPillAction.set(value); }

    // -- onClearAction
    /**
     * What a click on the pill's cross does.
     */
    private final ObjectProperty<Runnable> onClearAction = new SimpleObjectProperty<>(this, "onClearAction");
    public ObjectProperty<Runnable> onClearActionProperty() { return onClearAction; }
    public Runnable getOnClearAction() { return onClearAction.get(); }
    public void setOnClearAction(Runnable value) { onClearAction.set(value); }
}
