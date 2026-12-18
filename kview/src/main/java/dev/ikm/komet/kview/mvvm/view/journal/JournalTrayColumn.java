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

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ObservableValue;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

import java.util.ArrayList;
import java.util.List;

/**
 * The column beside the journal's sidebar that holds its trays in two slots, one above the other.
 * The top slot is the tray opened from the sidebar's upper buttons, which slides its own width in
 * and out; the bottom slot is a panel that is open or not ({@link #bottomOpenProperty()}).
 * <p>
 * Whichever is open alone takes the column's whole height. With both open the column is split by a
 * divider: the bottom panel takes the height its content asks for, up to half the column, until the
 * divider is dragged, and from then on the height it was dragged to. A double click on the divider
 * gives the split back to the content.
 * <p>
 * The column is as wide as the top slot. While the top slot is closed it is as wide as the bottom
 * panel asks to be; while a top tray is open the bottom panel takes that tray's width
 * ({@link #topPanelWidthProperty()}), so the two line up.
 * <p>
 * While the pointer is over the top tray, the column lays a {@link PanelMinimizeButton minimize
 * button} over the tray's top right corner, if the tray {@link #topMinimizableProperty() takes one};
 * the bottom panel has its own.
 * <p>
 * The column draws the shadows that show which of the journal's three levels is over which: the
 * sidebar on top, then the column, then the workspace. Each is a strip the pointer goes through.
 * While anything is open, the sidebar's shadow falls onto the column's left edge, laid over whatever
 * is open there, and the column's own falls onto the workspace, just past its right edge. While the
 * column is closed the sidebar stands two levels over the workspace, and its deeper shadow falls
 * straight onto it; a tray sliding in covers that shadow as it comes.
 */
public class JournalTrayColumn extends Region {

    /** The least height either panel is squeezed to by the other. */
    private static final double MIN_PANEL_HEIGHT = 96;

    private final Region divider = new Region();
    private final Region edgeShadow = new Region();
    private final Region castShadow = new Region();
    private final Region sidebarShadow = new Region();
    private final PanelMinimizeButton topMinimizeButton = new PanelMinimizeButton();
    /**
     * Holds the top tray's minimize button. Its padding, from the stylesheet, is how far the button
     * is in from the tray's corner.
     */
    private final StackPane topMinimizeCorner = new StackPane(topMinimizeButton);
    /** Whether the pointer is over whatever fills the top slot. */
    private final ObservableValue<Boolean> topHovered;
    private double dragStartY;
    private double dragStartHeight;

    /*=*************************************************************************
     *                                                                         *
     * Constructors                                                            *
     *                                                                         *
     ************************************************************************=*/

    /** Builds an empty column. */
    public JournalTrayColumn() {
        getStyleClass().add("journal-tray-column");

        divider.getStyleClass().add("tray-split-divider");
        divider.setCursor(Cursor.V_RESIZE);
        divider.setVisible(false);
        divider.setOnMousePressed(mouseEvent -> {
            dragStartY = mouseEvent.getSceneY();
            dragStartHeight = getBottom().getHeight();
            mouseEvent.consume();
        });
        divider.setOnMouseDragged(mouseEvent -> {
            setBottomHeight(Math.max(0, dragStartHeight - (mouseEvent.getSceneY() - dragStartY)));
            mouseEvent.consume();
        });
        divider.setOnMouseClicked(mouseEvent -> {
            if (mouseEvent.getButton() == MouseButton.PRIMARY && mouseEvent.getClickCount() == 2) {
                setBottomHeight(USE_COMPUTED_SIZE);
            }
            mouseEvent.consume();
        });

        edgeShadow.getStyleClass().add("tray-edge-shadow");
        edgeShadow.setMouseTransparent(true);
        edgeShadow.setVisible(false);
        castShadow.getStyleClass().add("tray-cast-shadow");
        castShadow.setMouseTransparent(true);
        castShadow.setVisible(false);
        sidebarShadow.getStyleClass().add("sidebar-cast-shadow");
        sidebarShadow.setMouseTransparent(true);

        topHovered = top.flatMap(Region::hoverProperty).orElse(false);
        topMinimizeButton.setId("trayMinimizeButton");
        topMinimizeCorner.getStyleClass().add("tray-minimize-corner");
        // Only the button takes the pointer: the tray under the rest of the corner is still reached.
        topMinimizeCorner.setPickOnBounds(false);
        topMinimizeCorner.setVisible(false);
        topMinimizeButton.setOnAction(_ -> {
            if (getOnMinimizeTop() != null) {
                getOnMinimizeTop().run();
            }
        });
        // The button lies over the tray, not in it, so the pointer on the button is off the tray.
        topHovered.subscribe(this::updateTopMinimizeButtonShown);
        topMinimizeButton.hoverProperty().subscribe(this::updateTopMinimizeButtonShown);
        topMinimizable.subscribe(this::requestLayout);

        top.subscribe(this::updateChildren);
        bottom.subscribe(this::updateChildren);
        bottomOpen.subscribe(this::updateBottomVisibility);
        topPanelWidth.subscribe(this::requestLayout);
        bottomHeight.subscribe(this::requestLayout);
        // The sidebar's shadow onto the workspace is there before the column is given anything to hold.
        updateChildren();
    }

    /*=*************************************************************************
     *                                                                         *
     * Private Implementation                                                  *
     *                                                                         *
     ************************************************************************=*/

    private void updateChildren() {
        List<Node> nodes = new ArrayList<>();
        // The sidebar's shadow onto the workspace comes first, so a tray sliding in covers it.
        nodes.add(sidebarShadow);
        if (getTop() != null) {
            nodes.add(getTop());
        }
        nodes.add(divider);
        if (getBottom() != null) {
            nodes.add(getBottom());
        }
        nodes.add(topMinimizeCorner);
        // The shadows of an open column come last, so they lie over the panels.
        nodes.add(edgeShadow);
        nodes.add(castShadow);
        getChildren().setAll(nodes);
        updateBottomVisibility();
    }

    private void updateBottomVisibility() {
        if (getBottom() != null) {
            getBottom().setVisible(isBottomOpen());
        }
        requestLayout();
    }

    /** The top tray's minimize button is there while the pointer is over the tray or over the button. */
    private void updateTopMinimizeButtonShown() {
        topMinimizeButton.setShown(topHovered.getValue() || topMinimizeButton.isHover());
    }

    /** The width the top slot takes now: nothing while no tray is open, part of a tray while it slides. */
    private double topWidth() {
        return getTop() == null ? 0 : snapSizeX(getTop().prefWidth(-1));
    }

    private boolean isBottomShown() {
        return getBottom() != null && isBottomOpen();
    }

    /** The width the bottom panel takes: the open top tray's, or what the panel itself asks for. */
    private double bottomWidth() {
        return snapSizeX(getTopPanelWidth() > 0 ? getTopPanelWidth() : getBottom().prefWidth(-1));
    }

    /** The bottom panel's height while the column is split, within what both panels need. */
    private double splitBottomHeight(double available, double width) {
        if (available <= 2 * MIN_PANEL_HEIGHT) {
            return snapSizeY(available / 2);
        }
        double wanted = getBottomHeight() >= 0
                ? getBottomHeight()
                : Math.min(getBottom().prefHeight(width), available / 2);
        return snapSizeY(Math.max(MIN_PANEL_HEIGHT, Math.min(available - MIN_PANEL_HEIGHT, wanted)));
    }

    @Override
    protected double computePrefWidth(double height) {
        return Math.max(topWidth(), isBottomShown() ? bottomWidth() : 0);
    }

    @Override
    protected double computeMinHeight(double width) {
        return getTop() == null ? 0 : getTop().minHeight(-1);
    }

    @Override
    protected void layoutChildren() {
        double width = getWidth();
        double height = getHeight();
        double topWidth = topWidth();
        boolean topShown = topWidth > 0;
        boolean bottomShown = isBottomShown();
        boolean split = topShown && bottomShown;
        divider.setVisible(split);

        double dividerHeight = split ? snapSizeY(divider.prefHeight(-1)) : 0;
        double bottomHeight = split ? splitBottomHeight(height - dividerHeight, width) : (bottomShown ? height : 0);
        double topHeight = height - dividerHeight - bottomHeight;

        if (getTop() != null) {
            // The top slot keeps its own width, which is what slides its tray in and out.
            getTop().resizeRelocate(0, 0, topWidth, bottomShown && !topShown ? height : topHeight);
        }
        if (split) {
            divider.resizeRelocate(0, topHeight, width, dividerHeight);
        }
        if (bottomShown) {
            getBottom().resizeRelocate(0, height - bottomHeight, width, bottomHeight);
        }

        // The top tray's minimize button lies over the tray's top right corner, as far in as the
        // stylesheet's padding puts it. It is left out while a tray sliding in or out is too narrow to
        // hold it, where it would lie over the sidebar.
        double cornerWidth = snapSizeX(topMinimizeCorner.prefWidth(-1));
        boolean minimizable = isTopMinimizable() && topWidth >= cornerWidth;
        topMinimizeCorner.setVisible(minimizable);
        if (minimizable) {
            topMinimizeCorner.resizeRelocate(topWidth - cornerWidth, 0, cornerWidth,
                    snapSizeY(topMinimizeCorner.prefHeight(-1)));
        }

        // The shadows run the column's whole height. The sidebar's onto the workspace is there until the
        // column is wide enough to cover all of it.
        double sidebarShadowWidth = snapSizeX(sidebarShadow.prefWidth(-1));
        sidebarShadow.setVisible(width < sidebarShadowWidth);
        sidebarShadow.resizeRelocate(0, 0, sidebarShadowWidth, height);

        // Those of an open column: one over its left edge, no wider than the column while a tray slides
        // in, and one past its right edge, over the workspace.
        boolean open = width > 0;
        edgeShadow.setVisible(open);
        castShadow.setVisible(open);
        if (open) {
            edgeShadow.resizeRelocate(0, 0, Math.min(width, snapSizeX(edgeShadow.prefWidth(-1))), height);
            castShadow.resizeRelocate(width, 0, snapSizeX(castShadow.prefWidth(-1)), height);
        }
    }

    /*=*************************************************************************
     *                                                                         *
     * Properties                                                              *
     *                                                                         *
     ************************************************************************=*/

    // -- top
    /** What fills the top slot: the container of the trays opened from the sidebar's upper buttons. */
    private final ObjectProperty<Region> top = new SimpleObjectProperty<>(this, "top");
    public ObjectProperty<Region> topProperty() { return top; }
    public Region getTop() { return top.get(); }
    public void setTop(Region value) { top.set(value); }

    // -- top minimizable
    /**
     * Whether the tray open in the top slot takes the column's minimize button, which lies over the
     * tray's top right corner while the pointer is over the tray. A tray that has a close button of
     * its own takes none.
     */
    private final BooleanProperty topMinimizable = new SimpleBooleanProperty(this, "topMinimizable", false);
    public BooleanProperty topMinimizableProperty() { return topMinimizable; }
    public boolean isTopMinimizable() { return topMinimizable.get(); }
    public void setTopMinimizable(boolean value) { topMinimizable.set(value); }

    // -- on minimize top
    /** What a press on the top tray's minimize button does. */
    private final ObjectProperty<Runnable> onMinimizeTop = new SimpleObjectProperty<>(this, "onMinimizeTop");
    public ObjectProperty<Runnable> onMinimizeTopProperty() { return onMinimizeTop; }
    public Runnable getOnMinimizeTop() { return onMinimizeTop.get(); }
    public void setOnMinimizeTop(Runnable value) { onMinimizeTop.set(value); }

    // -- bottom
    /** The panel of the bottom slot. */
    private final ObjectProperty<Region> bottom = new SimpleObjectProperty<>(this, "bottom");
    public ObjectProperty<Region> bottomProperty() { return bottom; }
    public Region getBottom() { return bottom.get(); }
    public void setBottom(Region value) { bottom.set(value); }

    // -- bottom open
    /** Whether the bottom panel is shown. */
    private final BooleanProperty bottomOpen = new SimpleBooleanProperty(this, "bottomOpen", false);
    public BooleanProperty bottomOpenProperty() { return bottomOpen; }
    public boolean isBottomOpen() { return bottomOpen.get(); }
    public void setBottomOpen(boolean value) { bottomOpen.set(value); }

    // -- top panel width
    /**
     * The full width of the tray open in the top slot, which the bottom panel takes as its own; 0 while
     * no tray is open there.
     */
    private final DoubleProperty topPanelWidth = new SimpleDoubleProperty(this, "topPanelWidth", 0);
    public DoubleProperty topPanelWidthProperty() { return topPanelWidth; }
    public double getTopPanelWidth() { return topPanelWidth.get(); }
    public void setTopPanelWidth(double value) { topPanelWidth.set(value); }

    // -- bottom height
    /**
     * The height the bottom panel is held at while both slots are open, as the divider was dragged;
     * {@link Region#USE_COMPUTED_SIZE} lets the panel's content decide, up to half the column.
     */
    private final DoubleProperty bottomHeight = new SimpleDoubleProperty(this, "bottomHeight", USE_COMPUTED_SIZE);
    public DoubleProperty bottomHeightProperty() { return bottomHeight; }
    public double getBottomHeight() { return bottomHeight.get(); }
    public void setBottomHeight(double value) { bottomHeight.set(value); }
}
