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
package dev.ikm.komet.kview.mvvm.view.journal;

import dev.ikm.komet.layout.alert.KlQuestionMark;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The journal's Windows panel: every window open on the journal, the ones in the part of the journal
 * on screen first, then the ones scrolled out of view, over a {@link JournalMap map} of the journal
 * docked at the bottom, which an arrow folds away. Pressing a row asks to go to its window; a row's
 * buttons and menu ask to bring the window here or to close it, alone or with others. A row and its
 * block on the map point at each other: the pointer over one marks the other.
 * <p>
 * The map is in one place at a time. While it is {@link #mapOnJournalProperty() on the journal}
 * itself, the panel keeps only the map's strip, which says so and has the button that brings the map
 * back here; the same button sends it to the journal again.
 * <p>
 * The panel knows nothing of the journal: it lists the {@link #getItems() items} it is given, draws
 * the journal's size and the part of it on screen as it is told them, and reports what the person
 * asks for through its handlers.
 */
public class JournalWindowsPanel extends VBox {

    private static final PseudoClass FOCUSED_WINDOW = PseudoClass.getPseudoClass("focused-window");
    private static final PseudoClass CREATING = PseudoClass.getPseudoClass("creating");
    private static final PseudoClass MAP_HOVER = PseudoClass.getPseudoClass("map-hover");
    private static final PseudoClass ON_JOURNAL = PseudoClass.getPseudoClass("on-journal");

    private final Label countLabel = new Label("0");
    private final VBox list = new VBox();
    private final Label emptyLabel = new Label("No windows are open on this journal.");
    private final JournalMap map = new JournalMap();
    /** The items as the list last showed them: where a window is on the journal is the map's business. */
    private List<JournalWindowItem> listed;

    /*=*************************************************************************
     *                                                                         *
     * Constructors                                                            *
     *                                                                         *
     ************************************************************************=*/

    /** Builds an empty panel. */
    public JournalWindowsPanel() {
        getStyleClass().add("journal-windows-panel");
        setId("journalWindowsPanel");

        Label title = new Label("WINDOWS");
        title.getStyleClass().add("title-label");
        countLabel.getStyleClass().add("count-pill");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        MenuItem closeAll = menuItem("Close all windows", "windows-close-icon", () -> {
            if (getOnCloseAll() != null) {
                getOnCloseAll().run();
            }
        });
        closeAll.setId("journalWindowsCloseAll");
        closeAll.disableProperty().bind(Bindings.isEmpty(items));
        ContextMenu panelMenu = new ContextMenu(closeAll);
        panelMenu.getStyleClass().add("klcontext-menu");
        Button more = iconButton("windows-more-icon", "More");
        more.setId("journalWindowsMore");
        more.setOnAction(actionEvent -> panelMenu.show(more, Side.BOTTOM, 0, 2));

        // The panel's minimize button is there only while the pointer is over the panel.
        PanelMinimizeButton minimize = new PanelMinimizeButton();
        minimize.setId("journalWindowsMinimize");
        minimize.shownProperty().bind(hoverProperty());
        minimize.setOnAction(_ -> {
            if (getOnMinimize() != null) {
                getOnMinimize().run();
            }
        });

        // The header's buttons are a group of their own, spaced by the stylesheet.
        HBox headerButtons = new HBox(more, minimize);
        headerButtons.getStyleClass().add("header-buttons");
        HBox header = new HBox(title, countLabel, spacer, headerButtons);
        header.getStyleClass().add("header");

        list.getStyleClass().add("window-list");
        emptyLabel.getStyleClass().add("empty-label");
        emptyLabel.setWrapText(true);
        ScrollPane scrollPane = new ScrollPane(list);
        scrollPane.getStyleClass().add("window-scroll");
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        // The list asks for no height of its own and takes what the header and the map leave, so in
        // too little room it is the list that gives way, and the map only once the list is gone.
        // What the list would like is added to the panel's own preferred height instead.
        scrollPane.setMinHeight(0);
        scrollPane.setPrefHeight(0);
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        Label mapTitle = new Label("JOURNAL MAP");
        mapTitle.getStyleClass().add("map-title");
        // The map is in one place at a time. While it is on the journal the strip says so, and the map
        // and the arrow that folds it are gone from here.
        Label mapPlace = new Label("On the journal");
        mapPlace.getStyleClass().add("map-place");
        mapPlace.visibleProperty().bind(mapOnJournal);
        mapPlace.managedProperty().bind(mapOnJournal);
        Region mapSpacer = new Region();
        HBox.setHgrow(mapSpacer, Priority.ALWAYS);
        Button place = iconButton("windows-map-place-icon", "Show the map on the journal");
        place.setId("journalWindowsMapPlace");
        place.setOnAction(actionEvent -> {
            setMapOnJournal(!isMapOnJournal());
            if (!isMapOnJournal()) {
                // Asked for here, the map is shown here, however it was folded when it left.
                setMapOpen(true);
            }
        });
        place.getTooltip().textProperty().bind(mapOnJournal.map(
                onJournal -> onJournal ? "Move the map into this panel" : "Show the map on the journal"));
        mapOnJournal.subscribe(onJournal -> {
            place.pseudoClassStateChanged(ON_JOURNAL, onJournal);
            showMapHover();
        });
        Button fold = iconButton("windows-fold-icon", "Hide the map");
        fold.setId("journalWindowsMapFold");
        fold.setOnAction(actionEvent -> setMapOpen(!isMapOpen()));
        fold.getTooltip().textProperty().bind(mapOpen.map(open -> open ? "Hide the map" : "Show the map"));
        // The arrow points the way the map will go: down to fold it away, up to bring it back.
        fold.getGraphic().rotateProperty().bind(mapOpen.map(open -> open ? 0 : 180));
        fold.visibleProperty().bind(mapOnJournal.not());
        fold.managedProperty().bind(mapOnJournal.not());
        HBox mapHeader = new HBox(mapTitle, mapPlace, mapSpacer, place, fold);
        mapHeader.getStyleClass().add("map-header");

        map.visibleProperty().bind(mapOpen.and(mapOnJournal.not()));
        map.managedProperty().bind(map.visibleProperty());
        map.journalWidthProperty().bind(journalWidth);
        map.journalHeightProperty().bind(journalHeight);
        map.visibleJournalBoundsProperty().bind(visibleJournalBounds);
        map.onGoToProperty().bind(onGoTo);
        map.onPanToProperty().bind(onPanTo);
        map.hoveredIdProperty().subscribe(this::showMapHover);
        journalMapHoveredId.subscribe(this::showMapHover);

        getChildren().addAll(header, scrollPane, mapHeader, map);

        items.subscribe(this::showItems);
        showItems();
    }

    /*=*************************************************************************
     *                                                                         *
     * Private Implementation                                                  *
     *                                                                         *
     ************************************************************************=*/

    /**
     * Shows the items again: on the map, and in the list the windows in view under their heading, then
     * the rest under theirs. The rows are left alone when only places on the journal changed, as they
     * do all the while a window is dragged.
     */
    private void showItems() {
        map.getItems().setAll(items);
        List<JournalWindowItem> listing = items.stream().map(item -> item.withBounds(null)).toList();
        if (listing.equals(listed)) {
            return;
        }
        listed = listing;
        map.setHighlightedId(null);
        countLabel.setText(Integer.toString(items.size()));
        List<Node> rows = new ArrayList<>();
        addSection(rows, "IN VIEW", items.stream().filter(JournalWindowItem::inView).toList());
        addSection(rows, "ELSEWHERE ON THE JOURNAL", items.stream().filter(item -> !item.inView()).toList());
        if (rows.isEmpty()) {
            rows.add(emptyLabel);
        }
        list.getChildren().setAll(rows);
        showMapHover();
    }

    @Override
    protected double computePrefHeight(double width) {
        return super.computePrefHeight(width) + list.prefHeight(-1);
    }

    /** Marks the row of the window whose block on the map the pointer is over, wherever the map is. */
    private void showMapHover() {
        // Both are read each time: one left unread would not tell of its next change.
        UUID onJournal = getJournalMapHoveredId();
        UUID inPanel = map.getHoveredId();
        UUID hovered = isMapOnJournal() ? onJournal : inPanel;
        for (Node node : list.getChildren()) {
            if (node instanceof WindowRow row) {
                row.pseudoClassStateChanged(MAP_HOVER, row.item.id().equals(hovered));
            }
        }
    }

    private void addSection(List<Node> rows, String name, List<JournalWindowItem> section) {
        if (section.isEmpty()) {
            return;
        }
        Label heading = new Label(name + " · " + section.size());
        heading.getStyleClass().add("section-label");
        rows.add(heading);
        section.forEach(item -> rows.add(new WindowRow(item)));
    }

    private static void ask(Consumer<JournalWindowItem> handler, JournalWindowItem item) {
        if (handler != null) {
            handler.accept(item);
        }
    }

    private static Button iconButton(String iconStyleClass, String tooltip) {
        Region icon = new Region();
        icon.getStyleClass().addAll("icon", iconStyleClass);
        Button button = new Button();
        button.getStyleClass().add("row-button");
        button.setGraphic(icon);
        button.setFocusTraversable(false);
        button.setTooltip(new Tooltip(tooltip));
        return button;
    }

    private static MenuItem menuItem(String text, String iconStyleClass, Runnable action) {
        MenuItem menuItem = new MenuItem(text);
        if (iconStyleClass != null) {
            Region icon = new Region();
            icon.getStyleClass().addAll(iconStyleClass, "icon-klcontext-menu");
            menuItem.setGraphic(icon);
        }
        menuItem.setOnAction(actionEvent -> action.run());
        return menuItem;
    }

    /** The miniature window in front of a row's title: a title tab over a body, or a plain card. */
    private static Node createGlyph(JournalWindowItem.Glyph glyph) {
        VBox box = new VBox();
        box.getStyleClass().addAll("window-glyph", glyph.getStyleClass());
        box.setFillWidth(false);
        if (glyph != JournalWindowItem.Glyph.CARD) {
            Region tab = new Region();
            tab.getStyleClass().add("glyph-tab");
            box.getChildren().add(tab);
        }
        Region body = new Region();
        body.getStyleClass().add("glyph-body");
        box.getChildren().add(body);
        return box;
    }

    /*=*************************************************************************
     *                                                                         *
     * Properties                                                              *
     *                                                                         *
     ************************************************************************=*/

    // -- items
    /**
     * The journal's windows. Those in view are listed first, then the others, each group in the
     * order it has here.
     */
    private final ObservableList<JournalWindowItem> items = FXCollections.observableArrayList();
    public ObservableList<JournalWindowItem> getItems() { return items; }

    // -- on go to
    /**
     * Called with a window's item when its row or its block on the map is pressed: scroll the journal
     * to the window and focus it.
     */
    private final ObjectProperty<Consumer<JournalWindowItem>> onGoTo = new SimpleObjectProperty<>(this, "onGoTo");
    public ObjectProperty<Consumer<JournalWindowItem>> onGoToProperty() { return onGoTo; }
    public Consumer<JournalWindowItem> getOnGoTo() { return onGoTo.get(); }
    public void setOnGoTo(Consumer<JournalWindowItem> value) { onGoTo.set(value); }

    // -- on bring here
    /** Called with a window's item to move the window into the part of the journal on screen. */
    private final ObjectProperty<Consumer<JournalWindowItem>> onBringHere = new SimpleObjectProperty<>(this, "onBringHere");
    public ObjectProperty<Consumer<JournalWindowItem>> onBringHereProperty() { return onBringHere; }
    public Consumer<JournalWindowItem> getOnBringHere() { return onBringHere.get(); }
    public void setOnBringHere(Consumer<JournalWindowItem> value) { onBringHere.set(value); }

    // -- on close
    /** Called with a window's item to close that window. */
    private final ObjectProperty<Consumer<JournalWindowItem>> onClose = new SimpleObjectProperty<>(this, "onClose");
    public ObjectProperty<Consumer<JournalWindowItem>> onCloseProperty() { return onClose; }
    public Consumer<JournalWindowItem> getOnClose() { return onClose.get(); }
    public void setOnClose(Consumer<JournalWindowItem> value) { onClose.set(value); }

    // -- on close others
    /** Called with a window's item to close every window but that one. */
    private final ObjectProperty<Consumer<JournalWindowItem>> onCloseOthers = new SimpleObjectProperty<>(this, "onCloseOthers");
    public ObjectProperty<Consumer<JournalWindowItem>> onCloseOthersProperty() { return onCloseOthers; }
    public Consumer<JournalWindowItem> getOnCloseOthers() { return onCloseOthers.get(); }
    public void setOnCloseOthers(Consumer<JournalWindowItem> value) { onCloseOthers.set(value); }

    // -- on close kind
    /** Called with a window's item to close every window of that item's kind. */
    private final ObjectProperty<Consumer<JournalWindowItem>> onCloseKind = new SimpleObjectProperty<>(this, "onCloseKind");
    public ObjectProperty<Consumer<JournalWindowItem>> onCloseKindProperty() { return onCloseKind; }
    public Consumer<JournalWindowItem> getOnCloseKind() { return onCloseKind.get(); }
    public void setOnCloseKind(Consumer<JournalWindowItem> value) { onCloseKind.set(value); }

    // -- on close all
    /** Called to close every window of the journal. */
    private final ObjectProperty<Runnable> onCloseAll = new SimpleObjectProperty<>(this, "onCloseAll");
    public ObjectProperty<Runnable> onCloseAllProperty() { return onCloseAll; }
    public Runnable getOnCloseAll() { return onCloseAll.get(); }
    public void setOnCloseAll(Runnable value) { onCloseAll.set(value); }

    // -- on minimize
    /** What a press on the panel's minimize button does: the journal closes the panel. */
    private final ObjectProperty<Runnable> onMinimize = new SimpleObjectProperty<>(this, "onMinimize");
    public ObjectProperty<Runnable> onMinimizeProperty() { return onMinimize; }
    public Runnable getOnMinimize() { return onMinimize.get(); }
    public void setOnMinimize(Runnable value) { onMinimize.set(value); }

    // -- on pan to
    /**
     * Called with the point of the journal that the top-left corner of the part on screen is asked to
     * move to, as the map's rectangle is dragged or the map is pressed outside it.
     */
    private final ObjectProperty<Consumer<Point2D>> onPanTo = new SimpleObjectProperty<>(this, "onPanTo");
    public ObjectProperty<Consumer<Point2D>> onPanToProperty() { return onPanTo; }
    public Consumer<Point2D> getOnPanTo() { return onPanTo.get(); }
    public void setOnPanTo(Consumer<Point2D> value) { onPanTo.set(value); }

    // -- journal width
    /** The width of the whole journal, in its own coordinates, for the map. */
    private final DoubleProperty journalWidth = new SimpleDoubleProperty(this, "journalWidth", 0);
    public DoubleProperty journalWidthProperty() { return journalWidth; }
    public double getJournalWidth() { return journalWidth.get(); }
    public void setJournalWidth(double value) { journalWidth.set(value); }

    // -- journal height
    /** The height of the whole journal, in its own coordinates, for the map. */
    private final DoubleProperty journalHeight = new SimpleDoubleProperty(this, "journalHeight", 0);
    public DoubleProperty journalHeightProperty() { return journalHeight; }
    public double getJournalHeight() { return journalHeight.get(); }
    public void setJournalHeight(double value) { journalHeight.set(value); }

    // -- visible journal bounds
    /** The part of the journal on screen, in the journal's coordinates: the rectangle outlined on the map. */
    private final ObjectProperty<Bounds> visibleJournalBounds =
            new SimpleObjectProperty<>(this, "visibleJournalBounds");
    public ObjectProperty<Bounds> visibleJournalBoundsProperty() { return visibleJournalBounds; }
    public Bounds getVisibleJournalBounds() { return visibleJournalBounds.get(); }
    public void setVisibleJournalBounds(Bounds value) { visibleJournalBounds.set(value); }

    // -- map open
    /** Whether the map is shown under the list; folded away, only its strip with the arrow is left. */
    private final BooleanProperty mapOpen = new SimpleBooleanProperty(this, "mapOpen", true);
    public BooleanProperty mapOpenProperty() { return mapOpen; }
    public boolean isMapOpen() { return mapOpen.get(); }
    public void setMapOpen(boolean value) { mapOpen.set(value); }

    // -- map on journal
    /**
     * Whether the map is shown on the journal itself instead of here. The panel then keeps only the
     * map's strip, whose button sets this back to false; the same button sets it to true again.
     */
    private final BooleanProperty mapOnJournal = new SimpleBooleanProperty(this, "mapOnJournal", false);
    public BooleanProperty mapOnJournalProperty() { return mapOnJournal; }
    public boolean isMapOnJournal() { return mapOnJournal.get(); }
    public void setMapOnJournal(boolean value) { mapOnJournal.set(value); }

    // -- highlighted id
    /**
     * The id of the window whose row the pointer is over, or null: the window for a map of the journal
     * shown elsewhere to outline, as the panel's own map does.
     */
    public ReadOnlyObjectProperty<UUID> highlightedIdProperty() { return map.highlightedIdProperty(); }
    public UUID getHighlightedId() { return map.getHighlightedId(); }

    // -- journal map hovered id
    /**
     * The id of the window whose block the pointer is over on a map of the journal shown elsewhere, or
     * null. While the map is on the journal, that window's row is marked.
     */
    private final ObjectProperty<UUID> journalMapHoveredId = new SimpleObjectProperty<>(this, "journalMapHoveredId");
    public ObjectProperty<UUID> journalMapHoveredIdProperty() { return journalMapHoveredId; }
    public UUID getJournalMapHoveredId() { return journalMapHoveredId.get(); }
    public void setJournalMapHoveredId(UUID value) { journalMapHoveredId.set(value); }

    /*=*************************************************************************
     *                                                                         *
     * Supporting Classes                                                      *
     *                                                                         *
     ************************************************************************=*/

    /**
     * A window's line: its glyph, its title, a mark if it waits for an answer, a dot if it has unpublished changes and, at the end, its
     * kind. Under the pointer the kind gives way to the menu and close buttons.
     */
    private final class WindowRow extends HBox {

        private final JournalWindowItem item;

        WindowRow(JournalWindowItem item) {
            this.item = item;
            getStyleClass().add("window-row");
            pseudoClassStateChanged(FOCUSED_WINDOW, item.focused());
            pseudoClassStateChanged(CREATING, item.creating());

            Label title = new Label(item.title());
            title.getStyleClass().add("row-title");
            title.setMinWidth(0);

            Region unpublishedDot = new Region();
            unpublishedDot.getStyleClass().add("unpublished-dot");
            unpublishedDot.setVisible(item.unpublished());
            unpublishedDot.setManaged(item.unpublished());
            Tooltip.install(unpublishedDot, new Tooltip("Has unpublished changes"));

            KlQuestionMark questionMark = new KlQuestionMark();
            questionMark.setQuestion(item.waitingWords());

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Label kind = new Label(item.creating() ? "Not saved" : item.kind());
            kind.getStyleClass().add("row-kind");
            kind.setMinWidth(Region.USE_PREF_SIZE);

            MenuItem closeOthers = menuItem("Close other windows", null, () -> ask(getOnCloseOthers(), item));
            closeOthers.setDisable(items.size() < 2);
            ContextMenu menu = new ContextMenu(
                    menuItem("Go to window", "windows-goto-icon", () -> ask(getOnGoTo(), item)),
                    menuItem("Bring window here", "windows-bring-icon", () -> ask(getOnBringHere(), item)),
                    new SeparatorMenuItem(),
                    menuItem("Close", "windows-close-icon", () -> ask(getOnClose(), item)),
                    closeOthers,
                    menuItem("Close all " + item.kind() + " windows", null, () -> ask(getOnCloseKind(), item)));
            menu.getStyleClass().add("klcontext-menu");

            Button more = iconButton("windows-more-icon", "More");
            more.setOnAction(actionEvent -> menu.show(more, Side.BOTTOM, 0, 2));
            Button close = iconButton("windows-close-icon", "Close window");
            close.getStyleClass().add("row-close-button");
            close.setOnAction(actionEvent -> ask(getOnClose(), item));
            HBox actions = new HBox(more, close);
            actions.getStyleClass().add("row-actions");
            actions.setMinWidth(Region.USE_PREF_SIZE);
            // The buttons stay while the row's menu is open, though the pointer has left the row for it.
            actions.visibleProperty().bind(hoverProperty().or(menu.showingProperty()));
            kind.visibleProperty().bind(actions.visibleProperty().not());
            StackPane end = new StackPane(kind, actions);
            end.getStyleClass().add("row-end");
            end.setMinWidth(Region.USE_PREF_SIZE);

            getChildren().addAll(createGlyph(item.glyph()), title, questionMark, unpublishedDot, spacer, end);

            // The pointer over the row outlines the window's block on the map.
            hoverProperty().subscribe(hovered -> {
                if (hovered) {
                    map.setHighlightedId(item.id());
                } else if (item.id().equals(map.getHighlightedId())) {
                    map.setHighlightedId(null);
                }
            });

            setOnMouseClicked(mouseEvent -> {
                if (mouseEvent.getButton() == MouseButton.PRIMARY && mouseEvent.isStillSincePress()) {
                    ask(getOnGoTo(), item);
                }
            });
            setOnContextMenuRequested(contextMenuEvent -> {
                menu.show(this, contextMenuEvent.getScreenX(), contextMenuEvent.getScreenY());
                contextMenuEvent.consume();
            });
        }
    }
}
