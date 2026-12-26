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

import dev.ikm.komet.layout.KlSidebarIcons;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.Side;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;
import javafx.scene.shape.SVGPath;

/**
 * The More button of the journal's sidebar: it stands for the panels that have no button of their own.
 * <p>
 * Pressed while it is not selected, it opens a context menu that lists those panels and stays
 * unselected; choosing a panel runs what the panel was added with, which is expected to open the
 * panel's tray and select this button. Pressed while it is selected, it lets go as any toggle of the sidebar does, so
 * the open tray closes. The button knows nothing of the trays themselves.
 */
public class SidebarMoreButton extends ToggleButton {

    /** How far to the right of the button the context menu opens: past the sidebar's edge. */
    private static final double CONTEXT_MENU_OFFSET_X = 12;

    /** How far above the button's top the context menu's top is. */
    private static final double CONTEXT_MENU_OFFSET_Y = -6;

    private final ContextMenu contextMenu = new ContextMenu();

    /*=*************************************************************************
     *                                                                         *
     * Constructors                                                            *
     *                                                                         *
     ************************************************************************=*/

    /**
     * Creates the button with no panels behind it.
     */
    public SidebarMoreButton() {
        getStyleClass().add("sidebar-more-button");
        SVGPath dots = new SVGPath();
        dots.setContent(KlSidebarIcons.DOTS);
        Region icon = new Region();
        icon.getStyleClass().add("icon");
        icon.setShape(dots);
        setGraphic(icon);
        setAccessibleText("More");
        setTooltip(new Tooltip("More"));

        Label headingLabel = new Label();
        headingLabel.textProperty().bind(heading);
        CustomMenuItem headingItem = new CustomMenuItem(headingLabel, false);
        headingItem.getStyleClass().add("sidebar-more-heading");
        headingItem.setDisable(true);          // not a choice: the keys step over it
        contextMenu.getStyleClass().add("sidebar-more-context-menu");
        contextMenu.getItems().add(headingItem);
    }

    /*=*************************************************************************
     *                                                                         *
     * Public API                                                              *
     *                                                                         *
     ************************************************************************=*/

    /**
     * Adds a panel to the context menu, after the ones already there.
     *
     * @param name           the panel's name
     * @param iconStyleClass the style class that draws the panel's icon
     * @param onChosen       what choosing the panel does
     */
    public void addPanel(String name, String iconStyleClass, Runnable onChosen) {
        Region icon = new Region();
        icon.getStyleClass().addAll("sidebar-more-panel-icon", iconStyleClass);
        MenuItem item = new MenuItem(name, icon);
        item.setOnAction(_ -> onChosen.run());
        contextMenu.getItems().add(item);
    }

    /**
     * Returns the context menu of panels, which is open only between a press of the unselected
     * button and a choice. It is not the control's own {@link #getContextMenu() context menu}: one
     * set there is shown relative to the window, so it would lose this button as its owner, and
     * with it the button's text size and the say over a press on the button.
     *
     * @return the context menu of panels
     */
    public ContextMenu getPanelsContextMenu() {
        return contextMenu;
    }

    /**
     * Opens the context menu while the button is not selected, and lets the button go while it is.
     * While the context menu is open, a press closes it.
     */
    @Override
    public void fire() {
        if (isSelected()) {
            super.fire();
        } else if (contextMenu.isShowing()) {
            contextMenu.hide();          // a press on its own button is not one the menu closes on by itself
        } else if (!isDisabled()) {
            contextMenu.show(this, Side.RIGHT, CONTEXT_MENU_OFFSET_X, CONTEXT_MENU_OFFSET_Y);
        }
    }

    /*=*************************************************************************
     *                                                                         *
     * Properties                                                              *
     *                                                                         *
     ************************************************************************=*/

    // -- heading
    /**
     * The line over the context menu's panels, saying what they have in common.
     */
    private final StringProperty heading = new SimpleStringProperty(this, "heading", "");
    public StringProperty headingProperty() { return heading; }
    public String getHeading() { return heading.get(); }
    public void setHeading(String value) { heading.set(value); }
}
