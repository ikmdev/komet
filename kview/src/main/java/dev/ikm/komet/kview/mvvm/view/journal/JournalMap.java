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
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A small picture of a whole journal: each window a block where the window is, in the colours of
 * its chrome, and the part of the journal on screen an outlined rectangle.
 * <p>
 * Clicking a block asks to go to its window. Dragging the rectangle, or pressing anywhere outside
 * it, asks to move the part on screen there. The map knows nothing of the journal: it draws the
 * {@link #getItems() items}, the {@link #journalWidthProperty() size} and the
 * {@link #visibleJournalBoundsProperty() part on screen} it is given, all in the journal's own
 * coordinates, and reports what the person asks for through its handlers.
 * <p>
 * The map keeps the journal's proportions: its height follows from its width, and in less room than
 * that it draws the journal smaller, centred.
 */
public class JournalMap extends Region {

    private static final PseudoClass FOCUSED_WINDOW = PseudoClass.getPseudoClass("focused-window");
    private static final PseudoClass CREATING = PseudoClass.getPseudoClass("creating");
    private static final PseudoClass HIGHLIGHTED = PseudoClass.getPseudoClass("highlighted");

    /** The least a block is drawn at, so a small window on a small map can still be seen and pressed. */
    private static final double MIN_BLOCK_SIZE = 6;

    private final Region journal = new Region();
    private final Region visibleFill = new Region();
    private final Region visibleOutline = new Region();
    private final Map<UUID, Block> blocks = new LinkedHashMap<>();

    /**
     * Where in the part on screen the press took hold of it, as an offset from that part's corner in the
     * journal's coordinates; null while the map is not being pressed.
     */
    private Point2D grip;

    /*=*************************************************************************
     *                                                                         *
     * Constructors                                                            *
     *                                                                         *
     ************************************************************************=*/

    /** Builds an empty map. */
    public JournalMap() {
        getStyleClass().add("journal-map");

        journal.getStyleClass().add("map-journal");
        visibleFill.getStyleClass().add("map-viewport-fill");
        visibleFill.setMouseTransparent(true);
        visibleOutline.getStyleClass().add("map-viewport-outline");
        visibleOutline.setMouseTransparent(true);
        getChildren().addAll(journal, visibleFill, visibleOutline);

        items.subscribe(this::showItems);
        journalWidth.subscribe(this::requestLayout);
        journalHeight.subscribe(this::requestLayout);
        visibleJournalBounds.subscribe(this::requestLayout);
        highlightedId.subscribe(this::showHighlight);

        setOnMousePressed(this::onPressed);
        setOnMouseDragged(this::onDragged);
        setOnMouseReleased(mouseEvent -> grip = null);
        setOnMouseClicked(this::onClicked);
    }

    /*=*************************************************************************
     *                                                                         *
     * Public API                                                              *
     *                                                                         *
     ************************************************************************=*/

    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    /*=*************************************************************************
     *                                                                         *
     * Private Implementation                                                  *
     *                                                                         *
     ************************************************************************=*/

    /**
     * Brings the blocks in step with the items: one block for each window with a place on the
     * journal, kept from one reading of the items to the next so a window being moved only moves
     * its block.
     */
    private void showItems() {
        List<Node> drawn = new ArrayList<>();
        drawn.add(journal);
        drawn.add(visibleFill);
        Block focused = null;
        Map<UUID, Block> kept = new LinkedHashMap<>();
        for (JournalWindowItem item : items) {
            if (item.bounds() == null) {
                continue;
            }
            Block block = blocks.containsKey(item.id()) ? blocks.get(item.id()) : new Block();
            block.show(item);
            kept.put(item.id(), block);
            if (item.focused()) {
                focused = block;
            } else {
                drawn.add(block);
            }
        }
        // The window being worked in is drawn over the others, as it is on the journal.
        if (focused != null) {
            drawn.add(focused);
        }
        drawn.add(visibleOutline);

        blocks.clear();
        blocks.putAll(kept);
        if (getHoveredId() != null && !blocks.containsKey(getHoveredId())) {
            hoveredId.set(null);
        }
        if (!drawn.equals(getChildren())) {
            getChildren().setAll(drawn);
        }
        showHighlight();
        requestLayout();
    }

    private void showHighlight() {
        blocks.forEach((id, block) -> block.pseudoClassStateChanged(HIGHLIGHTED, id.equals(getHighlightedId())));
    }

    /** How many of the map's pixels one of the journal's takes, in the room the map has now. */
    private double scale() {
        double width = getWidth() - snappedLeftInset() - snappedRightInset();
        double height = getHeight() - snappedTopInset() - snappedBottomInset();
        if (getJournalWidth() <= 0 || getJournalHeight() <= 0 || width <= 0 || height <= 0) {
            return 0;
        }
        return Math.min(width / getJournalWidth(), height / getJournalHeight());
    }

    /** The map's x of the journal's left edge: the journal is centred in the width it does not fill. */
    private double originX() {
        double width = getWidth() - snappedLeftInset() - snappedRightInset();
        return snappedLeftInset() + (width - getJournalWidth() * scale()) / 2;
    }

    private Point2D toJournal(double x, double y) {
        double scale = scale();
        return new Point2D((x - originX()) / scale, (y - snappedTopInset()) / scale);
    }

    private void onPressed(MouseEvent mouseEvent) {
        Bounds visible = getVisibleJournalBounds();
        if (mouseEvent.getButton() != MouseButton.PRIMARY || visible == null || scale() == 0) {
            return;
        }
        Point2D at = toJournal(mouseEvent.getX(), mouseEvent.getY());
        if (visible.contains(at)) {
            grip = at.subtract(visible.getMinX(), visible.getMinY());
        } else {
            // Outside the part on screen: that part is taken by its middle. A press on a block may be
            // a click on it, so the journal only moves once the pointer is dragged.
            grip = new Point2D(visible.getWidth() / 2, visible.getHeight() / 2);
            if (!(mouseEvent.getTarget() instanceof Block)) {
                panTo(at);
            }
        }
    }

    private void onDragged(MouseEvent mouseEvent) {
        if (grip != null && !mouseEvent.isStillSincePress()) {
            panTo(toJournal(mouseEvent.getX(), mouseEvent.getY()));
        }
    }

    private void onClicked(MouseEvent mouseEvent) {
        if (mouseEvent.getButton() == MouseButton.PRIMARY && mouseEvent.isStillSincePress()
                && mouseEvent.getTarget() instanceof Block block && getOnGoTo() != null) {
            getOnGoTo().accept(block.item);
        }
    }

    /** Asks for the part on screen to be moved so that the point it is held by is under the pointer. */
    private void panTo(Point2D at) {
        if (getOnPanTo() == null) {
            return;
        }
        Bounds visible = getVisibleJournalBounds();
        double x = Math.clamp(at.getX() - grip.getX(), 0, Math.max(0, getJournalWidth() - visible.getWidth()));
        double y = Math.clamp(at.getY() - grip.getY(), 0, Math.max(0, getJournalHeight() - visible.getHeight()));
        getOnPanTo().accept(new Point2D(x, y));
    }

    @Override
    protected double computeMinWidth(double height) {
        return snappedLeftInset() + snappedRightInset();
    }

    @Override
    protected double computeMinHeight(double width) {
        return snappedTopInset() + snappedBottomInset();
    }

    @Override
    protected double computePrefWidth(double height) {
        return snappedLeftInset() + snappedRightInset();
    }

    @Override
    protected double computePrefHeight(double width) {
        double inside = width - snappedLeftInset() - snappedRightInset();
        if (inside <= 0 || getJournalWidth() <= 0) {
            return snappedTopInset() + snappedBottomInset();
        }
        return snappedTopInset() + snappedBottomInset() + snapSizeY(inside * getJournalHeight() / getJournalWidth());
    }

    @Override
    protected void layoutChildren() {
        double scale = scale();
        double left = originX();
        double top = snappedTopInset();
        double width = getJournalWidth() * scale;
        double height = getJournalHeight() * scale;
        journal.resizeRelocate(left, top, width, height);

        for (Block block : blocks.values()) {
            Bounds place = block.item.bounds();
            double blockWidth = Math.max(MIN_BLOCK_SIZE, place.getWidth() * scale);
            double blockHeight = Math.max(MIN_BLOCK_SIZE, place.getHeight() * scale);
            block.resizeRelocate(
                    Math.round(left + place.getMinX() * scale), Math.round(top + place.getMinY() * scale),
                    Math.round(blockWidth), Math.round(blockHeight));
        }

        Bounds visible = getVisibleJournalBounds();
        boolean shown = visible != null && scale > 0;
        visibleFill.setVisible(shown);
        visibleOutline.setVisible(shown);
        if (shown) {
            // No more than the journal itself: the part on screen can reach past its edges.
            double minX = Math.max(0, visible.getMinX());
            double minY = Math.max(0, visible.getMinY());
            double maxX = Math.min(getJournalWidth(), visible.getMaxX());
            double maxY = Math.min(getJournalHeight(), visible.getMaxY());
            double x = Math.round(left + minX * scale);
            double y = Math.round(top + minY * scale);
            double w = Math.round(Math.max(0, maxX - minX) * scale);
            double h = Math.round(Math.max(0, maxY - minY) * scale);
            visibleFill.resizeRelocate(x, y, w, h);
            visibleOutline.resizeRelocate(x, y, w, h);
        }
    }

    /*=*************************************************************************
     *                                                                         *
     * Properties                                                              *
     *                                                                         *
     ************************************************************************=*/

    // -- items
    /**
     * The journal's windows. Those with {@link JournalWindowItem#bounds() bounds} are drawn, the one
     * being worked in over the others.
     */
    private final ObservableList<JournalWindowItem> items = FXCollections.observableArrayList();
    public ObservableList<JournalWindowItem> getItems() { return items; }

    // -- journal width
    /** The width of the whole journal, in its own coordinates. */
    private final DoubleProperty journalWidth = new SimpleDoubleProperty(this, "journalWidth", 0);
    public DoubleProperty journalWidthProperty() { return journalWidth; }
    public double getJournalWidth() { return journalWidth.get(); }
    public void setJournalWidth(double value) { journalWidth.set(value); }

    // -- journal height
    /** The height of the whole journal, in its own coordinates. */
    private final DoubleProperty journalHeight = new SimpleDoubleProperty(this, "journalHeight", 0);
    public DoubleProperty journalHeightProperty() { return journalHeight; }
    public double getJournalHeight() { return journalHeight.get(); }
    public void setJournalHeight(double value) { journalHeight.set(value); }

    // -- visible journal bounds
    /** The part of the journal on screen, in the journal's coordinates; null draws no rectangle. */
    private final ObjectProperty<Bounds> visibleJournalBounds =
            new SimpleObjectProperty<>(this, "visibleJournalBounds");
    public ObjectProperty<Bounds> visibleJournalBoundsProperty() { return visibleJournalBounds; }
    public Bounds getVisibleJournalBounds() { return visibleJournalBounds.get(); }
    public void setVisibleJournalBounds(Bounds value) { visibleJournalBounds.set(value); }

    // -- highlighted id
    /** The id of the window whose block is outlined, as the one something else points at; or null. */
    private final ObjectProperty<UUID> highlightedId = new SimpleObjectProperty<>(this, "highlightedId");
    public ObjectProperty<UUID> highlightedIdProperty() { return highlightedId; }
    public UUID getHighlightedId() { return highlightedId.get(); }
    public void setHighlightedId(UUID value) { highlightedId.set(value); }

    // -- hovered id
    /** The id of the window whose block the pointer is over, or null. */
    private final ReadOnlyObjectWrapper<UUID> hoveredId = new ReadOnlyObjectWrapper<>(this, "hoveredId");
    public ReadOnlyObjectProperty<UUID> hoveredIdProperty() { return hoveredId.getReadOnlyProperty(); }
    public UUID getHoveredId() { return hoveredId.get(); }

    // -- on go to
    /** Called with a window's item when its block is clicked: scroll the journal to the window and focus it. */
    private final ObjectProperty<Consumer<JournalWindowItem>> onGoTo = new SimpleObjectProperty<>(this, "onGoTo");
    public ObjectProperty<Consumer<JournalWindowItem>> onGoToProperty() { return onGoTo; }
    public Consumer<JournalWindowItem> getOnGoTo() { return onGoTo.get(); }
    public void setOnGoTo(Consumer<JournalWindowItem> value) { onGoTo.set(value); }

    // -- on pan to
    /**
     * Called with the point of the journal that the top-left corner of the part on screen is asked to
     * move to, while the rectangle is dragged or after a press outside it. The point keeps that part
     * inside the journal.
     */
    private final ObjectProperty<Consumer<Point2D>> onPanTo = new SimpleObjectProperty<>(this, "onPanTo");
    public ObjectProperty<Consumer<Point2D>> onPanToProperty() { return onPanTo; }
    public Consumer<Point2D> getOnPanTo() { return onPanTo.get(); }
    public void setOnPanTo(Consumer<Point2D> value) { onPanTo.set(value); }

    /*=*************************************************************************
     *                                                                         *
     * Supporting Classes                                                      *
     *                                                                         *
     ************************************************************************=*/

    /** A window on the map. */
    private final class Block extends Region {

        private final Tooltip tooltip = new Tooltip();
        private final KlQuestionMark questionMark = new KlQuestionMark();
        private JournalWindowItem item;

        Block() {
            getStyleClass().add("map-block");
            questionMark.setMouseTransparent(true);   // a press on it is a press on the block
            getChildren().add(questionMark);
            Tooltip.install(this, tooltip);
            hoverProperty().subscribe(hovered -> {
                if (hovered) {
                    hoveredId.set(item.id());
                } else if (item != null && item.id().equals(getHoveredId())) {
                    hoveredId.set(null);
                }
            });
        }

        void show(JournalWindowItem item) {
            this.item = item;
            List<String> styleClasses = List.of("map-block", item.glyph().getStyleClass());
            if (!styleClasses.equals(getStyleClass())) {
                getStyleClass().setAll(styleClasses);
            }
            pseudoClassStateChanged(FOCUSED_WINDOW, item.focused());
            pseudoClassStateChanged(CREATING, item.creating());
            questionMark.setQuestion(item.waitingWords());
            String words = item.question() == null ? item.title() : item.title() + "\n" + item.waitingWords();
            tooltip.setText(words);
            setAccessibleText(words);
        }

        /** The mark keeps its size in the middle of the block, however small the block is. */
        @Override
        protected void layoutChildren() {
            double width = questionMark.prefWidth(-1);
            double height = questionMark.prefHeight(-1);
            questionMark.resizeRelocate(snapPositionX((getWidth() - width) / 2), snapPositionY((getHeight() - height) / 2),
                    width, height);
        }
    }
}
