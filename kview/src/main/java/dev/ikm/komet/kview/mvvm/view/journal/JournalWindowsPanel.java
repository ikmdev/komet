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

import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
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
import java.util.function.Consumer;

/**
 * The journal's Windows panel: every window open on the journal, the ones in the part of the journal
 * on screen first, then the ones scrolled out of view. Pressing a row asks to go to its window; a
 * row's buttons and menu ask to bring the window here or to close it, alone or with others.
 * <p>
 * The panel knows nothing of the journal: it lists the {@link #getItems() items} it is given and
 * reports what the person asks for through its handlers.
 */
public class JournalWindowsPanel extends VBox {

    private static final PseudoClass FOCUSED_WINDOW = PseudoClass.getPseudoClass("focused-window");
    private static final PseudoClass CREATING = PseudoClass.getPseudoClass("creating");

    private final Label countLabel = new Label("0");
    private final VBox list = new VBox();
    private final Label emptyLabel = new Label("No windows are open on this journal.");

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

        HBox header = new HBox(title, countLabel, spacer, more);
        header.getStyleClass().add("header");

        list.getStyleClass().add("window-list");
        emptyLabel.getStyleClass().add("empty-label");
        emptyLabel.setWrapText(true);
        ScrollPane scrollPane = new ScrollPane(list);
        scrollPane.getStyleClass().add("window-scroll");
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setMinHeight(0);
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        getChildren().addAll(header, scrollPane);

        items.subscribe(this::showItems);
        showItems();
    }

    /*=*************************************************************************
     *                                                                         *
     * Private Implementation                                                  *
     *                                                                         *
     ************************************************************************=*/

    /** Lists the items again: the windows in view under their heading, then the rest under theirs. */
    private void showItems() {
        countLabel.setText(Integer.toString(items.size()));
        List<Node> rows = new ArrayList<>();
        addSection(rows, "IN VIEW", items.stream().filter(JournalWindowItem::inView).toList());
        addSection(rows, "ELSEWHERE ON THE JOURNAL", items.stream().filter(item -> !item.inView()).toList());
        if (rows.isEmpty()) {
            rows.add(emptyLabel);
        }
        list.getChildren().setAll(rows);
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
    /** Called with a window's item when its row is pressed: scroll the journal to the window and focus it. */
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

    /*=*************************************************************************
     *                                                                         *
     * Supporting Classes                                                      *
     *                                                                         *
     ************************************************************************=*/

    /**
     * A window's line: its glyph, its title, a dot if it has unpublished changes and, at the end, its
     * kind. Under the pointer the kind gives way to the menu and close buttons.
     */
    private final class WindowRow extends HBox {

        WindowRow(JournalWindowItem item) {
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

            getChildren().addAll(createGlyph(item.glyph()), title, unpublishedDot, spacer, end);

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
