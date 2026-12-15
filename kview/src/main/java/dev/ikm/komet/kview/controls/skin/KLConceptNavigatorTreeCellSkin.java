package dev.ikm.komet.kview.controls.skin;

import dev.ikm.komet.kview.controls.ConceptNavigatorTreeItem;
import dev.ikm.komet.kview.controls.KLConceptNavigatorControl;
import dev.ikm.komet.kview.controls.KLConceptNavigatorTreeCell;
import dev.ikm.komet.kview.controls.LineageBox;
import dev.ikm.tinkar.terms.ConceptFacade;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TreeView;
import javafx.scene.control.skin.TreeCellSkin;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.ArcTo;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

/**
 * <p>Custom skin implementation for the {@link KLConceptNavigatorTreeCell} control.
 * Uses a {@link ConceptFacade} as the type of the value contained within the
 * {@link ConceptNavigatorTreeItem}
 * <p>Besides rendering as usual the graphic node of the cell (a {@link dev.ikm.komet.kview.controls.ConceptTile}),
 * this implementation also takes care of adding the connecting lines that belong to
 * the cell, the {@link LineageBox}, the tags, and the row that says the children of the concept are loading,
 * which are added to the cell as extra nodes, and rendered accordingly during the {@link #layoutChildren(double, double, double, double)} pass.
 */
public class KLConceptNavigatorTreeCellSkin extends TreeCellSkin<ConceptFacade> {

    private static final PseudoClass SHOW_TAGS_PSEUDO_CLASS = PseudoClass.getPseudoClass("show-tags");
    private static final ResourceBundle resources = ResourceBundle.getBundle("dev.ikm.komet.kview.controls.concept-navigator");
    /** The space between the concept tile and the row below it that says its children are loading. */
    private static final double LOADING_ROW_GAP = 2;

    private ConceptNavigatorTreeItem treeItem;
    private final KLConceptNavigatorTreeCell treeCell;
    private final KLConceptNavigatorControl treeView;
    private final LineageBox lineageBox;
    private final HBox tagBox;
    private final StackPane loadingRow;
    private final TextFlow loadingText = new TextFlow();
    private double cellHeight, expandedHeight, loadingHeight;
    private List<ConnectionSpec> connectionSpecs = List.of();
    /** The lines drawn for {@link #connectionSpecs}. */
    private List<Path> connectionPaths = List.of();

    /**
     * <p>Creates a new KLConceptNavigatorTreeCellSkin instance.
     * <p>Creates also a {@link LineageBox} instance and an {@link HBox} instance for the tags,
     * which will be added as children to the cell only when needed.
     * @param treeCell The control that this skin should be installed onto.
     * @see KLConceptNavigatorTreeCell#viewLineageProperty()
     * @see KLConceptNavigatorTreeCell#tagProperty()
     */
    public KLConceptNavigatorTreeCellSkin(KLConceptNavigatorTreeCell treeCell) {
        super(treeCell);
        this.treeCell = treeCell;
        treeItem = (ConceptNavigatorTreeItem) treeCell.getTreeItem();
        treeView = (KLConceptNavigatorControl) treeCell.getTreeView();
        registerChangeListener(treeCell.treeItemProperty(), _ -> {
            treeItem = (ConceptNavigatorTreeItem) treeCell.getTreeItem();
            getSkinnable().requestLayout();
        });

        lineageBox = new LineageBox();
        lineageBox.setNavigator(treeView.getNavigator());
        registerChangeListener(treeView.navigatorProperty(), _ -> lineageBox.setNavigator(treeView.getNavigator()));
        registerChangeListener(treeCell.viewLineageProperty(), _ -> {
            boolean viewLineage = treeCell.isViewLineage();
            if (viewLineage && !getChildren().contains(lineageBox)) {
                getChildren().add(lineageBox);
            }
            lineageBox.setVisible(viewLineage);
            lineageBox.setConcept(viewLineage ? treeItem : null);
            getSkinnable().requestLayout();
        });

        Label tagLabel = new Label();
        tagLabel.getStyleClass().add("tag-label");
        tagBox = new HBox(tagLabel);
        tagBox.getStyleClass().add("tag-box");
        tagBox.managedProperty().bind(tagBox.visibleProperty());
        tagBox.setVisible(treeView.isShowTags());
        registerChangeListener(treeView.showTagsProperty(), _ -> {
            tagBox.setVisible(treeView.isShowTags());
            getSkinnable().requestLayout();
        });
        registerChangeListener(treeCell.tagProperty(), _ -> {
            if (!getChildren().contains(tagBox)) {
                getChildren().add(tagBox);
            }
            tagLabel.setText(resources.getString("tag." + treeCell.getTag().toString().toLowerCase(Locale.ROOT)));
            getSkinnable().requestLayout();
        });

        registerChangeListener(treeView.showTagsProperty(), _ ->
                treeCell.pseudoClassStateChanged(SHOW_TAGS_PSEUDO_CLASS, treeView.isShowTags()));

        // The bar runs without an end: only the count is known, not how far the building is.
        ProgressBar loadingBar = new ProgressBar();
        loadingBar.setMaxWidth(Double.MAX_VALUE);
        loadingText.getStyleClass().add("loading-text");
        loadingText.setMaxHeight(Region.USE_PREF_SIZE);
        loadingRow = new StackPane(loadingText, loadingBar);
        loadingRow.getStyleClass().add("loading-row");
        StackPane.setAlignment(loadingText, Pos.CENTER_LEFT);
        StackPane.setMargin(loadingText, new Insets(0, 6, 0, 8));
        StackPane.setAlignment(loadingBar, Pos.BOTTOM_CENTER);
        // In the cell only while it shows, so that its bar does not run for nothing.
        registerChangeListener(treeCell.loadingMessageProperty(), _ -> {
            String message = treeCell.getLoadingMessage();
            if (message != null) {
                showLoadingText(message);
                if (!getChildren().contains(loadingRow)) {
                    getChildren().add(loadingRow);
                }
            } else {
                getChildren().remove(loadingRow);
            }
            getSkinnable().requestLayout();
        });

    }

    /** Shows a text in the loading row, with the parts between asterisks stronger than the rest. */
    private void showLoadingText(String text) {
        String[] parts = text.split("\\*", -1);
        loadingText.getChildren().clear();
        for (int index = 0; index < parts.length; index++) {
            Text part = new Text(parts[index]);
            part.getStyleClass().add(index % 2 == 1 ? "loading-count" : "loading-label");
            loadingText.getChildren().add(part);
        }
    }

    /** The height the loading row takes below the concept tile, with the space between the two; 0 when it is not shown. */
    private double computeLoadingHeight() {
        Node graphic = getSkinnable().getGraphic();
        return treeCell.getLoadingMessage() != null && graphic != null ? graphic.prefHeight(-1) + LOADING_ROW_GAP : 0;
    }

    /**
     * <p>Calculates the preferred height of this skin, taking into account the height needed for the {@link LineageBox}
     * if it is visible</p>
     * @param width the width that should be used if preferred height depends on it
     * @param topInset the pixel snapped top inset
     * @param rightInset the pixel snapped right inset
     * @param bottomInset the pixel snapped bottom inset
     * @param leftInset  the pixel snapped left inset
     * @return
     */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset, double bottomInset, double leftInset) {
        double labelHeight = super.computePrefHeight(width, topInset, rightInset, bottomInset, leftInset);

        if (treeCell.isViewLineage()) {
            labelHeight += Math.min(lineageBox.prefHeight(treeCell.getWidth()), lineageBox.maxHeight(treeCell.getWidth()));
        }
        labelHeight += computeLoadingHeight();

        return labelHeight;
    }

    /**
     * <p>Calculates the preferred width of this skin, removing the disclosure node width.
     * @param height the height that should be used if preferred width depends on it
     * @param topInset the pixel snapped top inset
     * @param rightInset the pixel snapped right inset
     * @param bottomInset the pixel snapped bottom inset
     * @param leftInset  the pixel snapped left inset
     * @return
     */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset, double bottomInset, double leftInset) {
        double labelWidth = super.computePrefWidth(height, topInset, rightInset, bottomInset, leftInset);

        double pw = snappedLeftInset() + snappedRightInset();

        TreeView<ConceptFacade> tree = getSkinnable().getTreeView();
        if (tree == null) return pw;

        if (treeItem == null) return pw;

        pw = labelWidth;

        int level = tree.getTreeItemLevel(treeItem);
        if (!tree.isShowRoot()) level--;
        pw += getIndent() * level;

        return pw;
    }

    /**
     * <p>Layout pass that removes the disclosure node, and adds the connecting lines, and
     * the {@link LineageBox} and tags box, when visible</p>
     * @param x the x position
     * @param y the y position
     * @param w the width
     * @param h the height
     */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        TreeView<ConceptFacade> tree = getSkinnable().getTreeView();
        if (tree == null) return;

        int level = tree.getTreeItemLevel(treeItem);
        if (!tree.isShowRoot()) level--;
        double leftMargin = getIndent() * level;
        x += leftMargin;

        final int padding = treeItem != null && treeItem.getGraphic() == null ? 0 : 3;
        x += padding;
        w -= (leftMargin + padding);

        Node graphic = getSkinnable().getGraphic();
        if (graphic != null && !getChildren().contains(graphic)) {
            getChildren().add(graphic);
        }

        boolean expanded = treeItem != null && treeItem.isViewLineage();
        expandedHeight = expanded ? Math.min(lineageBox.prefHeight(w), lineageBox.maxHeight(w)) : 0;
        if (expanded) {
            y += expandedHeight;
            h -= expandedHeight;
        }
        // The row that says the children are loading sits below the tile, one level in, where they will appear.
        loadingHeight = computeLoadingHeight();
        h -= loadingHeight;
        if (loadingHeight > 0) {
            loadingRow.resizeRelocate(x + getIndent(), y + h + LOADING_ROW_GAP, w - getIndent(), loadingHeight - LOADING_ROW_GAP);
        }

        layoutLabelInArea(x, y, w, h);

        cellHeight = h + snappedTopInset() + snappedBottomInset();
        updateConnections();

        if (expanded) {
            if (!getChildren().contains(lineageBox)) {
                getChildren().add(lineageBox);
            }
            double cellPadding = treeCell.getInsets().getLeft();
            lineageBox.resizeRelocate(cellPadding, y - expandedHeight, getSkinnable().getWidth() - cellPadding, expandedHeight);
            lineageBox.toFront();
        }

        if (!getChildren().contains(tagBox)) {
            getChildren().add(tagBox);
        }
        tagBox.toBack();
        tagBox.resizeRelocate(0, y, w, h);

    }

    private void updateConnections() {
        ConceptNavigatorTreeItem model = (ConceptNavigatorTreeItem) getSkinnable().getTreeItem();
        if (treeView == null || model == null) {
            return;
        }
        int level = getLevel(model);
        double padding = treeCell.getInsets().getLeft() - 1;
        double indent = getIndent();
        double conceptTileHeight = treeCell.getHeight() - expandedHeight - loadingHeight;
        List<ConnectionSpec> specs = new ArrayList<>();
        int start = treeView.isShowRoot() ? 1 : 0;
        for (int i = start; i < level; i++) {
            double x = 10 + indent * i + padding;
            if (i < level - 1) {
                ConceptNavigatorTreeItem ancestor = getAncestor(model, i + 1);
                if (ancestor.nextSibling() != null) {
                    specs.add(new ConnectionSpec(false, x, "dashed-line", false, conceptTileHeight, expandedHeight, loadingHeight));
                    specs.add(new ConnectionSpec(false, x, "solid-line-" + (i - start), false, conceptTileHeight, expandedHeight, loadingHeight));
                }
            } else {
                specs.add(new ConnectionSpec(true, x, "dashed-curved-line", model.nextSibling() == null, conceptTileHeight, expandedHeight, loadingHeight));
                specs.add(new ConnectionSpec(false, x, "solid-line-" + (i - start), false, conceptTileHeight, expandedHeight, loadingHeight));
                specs.add(new ConnectionSpec(true, x, "solid-curved-line", true, conceptTileHeight, expandedHeight, loadingHeight));
            }
        }
        // Paths are recreated each pass; comparing the Path nodes themselves is always
        // false (Node never overrides equals()), so compare on this value-based spec instead
        // to avoid rebuilding the child list — and re-triggering CSS/layout — every pulse.
        // #238: The lines also have to be in the cell still: it drops them when it is emptied, and so does
        // the label when its graphic changes, and a reused cell often needs the very same lines again.
        if (specs.equals(connectionSpecs) && getChildren().containsAll(connectionPaths)) {
            return;
        }
        connectionSpecs = specs;
        List<Path> oldPaths = getChildren().stream()
                .filter(Path.class::isInstance)
                .map(Path.class::cast)
                .toList();
        connectionPaths = specs.stream()
                .map(spec -> spec.curved()
                        ? getCurvedLine(spec.x(), spec.isLastSibling(), spec.styleClass())
                        : getLine(spec.x(), spec.styleClass()))
                .toList();
        getChildren().removeAll(oldPaths);
        getChildren().addAll(connectionPaths);
    }

    /**
     * <p>Value-based description of a connecting line, used to detect whether the set of
     * lines actually changed between layout passes without relying on {@link Path} identity.
     * @param curved whether this is a curved connector ({@link #getCurvedLine}) or a straight one ({@link #getLine})
     * @param x the x coordinate based on the indentation level for this line
     * @param styleClass the style class to be applied to this line
     * @param isLastSibling if the treeItem for this cell is the last sibling (curved connectors only)
     * @param conceptTileHeight the height of the concept tile, used to compute the line's endpoints
     * @param expandedHeight the height of the {@link LineageBox}, used to compute the line's endpoints
     * @param loadingHeight the height of the row that says the children are loading, which a line to the next sibling crosses
     */
    private record ConnectionSpec(boolean curved, double x, String styleClass, boolean isLastSibling,
                                   double conceptTileHeight, double expandedHeight, double loadingHeight) {
    }

    private ConceptNavigatorTreeItem getAncestor(ConceptNavigatorTreeItem treeItem, int level) {
        if (treeItem == null) {
            return null;
        }
        ConceptNavigatorTreeItem ancestor = (ConceptNavigatorTreeItem) treeItem.getParent();
        while (ancestor != null) {
            if (getLevel(ancestor) == level) {
                return ancestor;
            }
            ancestor = (ConceptNavigatorTreeItem) ancestor.getParent();
        }
        return null;
    }

    private int getLevel(ConceptNavigatorTreeItem model) {
        return treeView.getTreeItemLevel(model) - (treeView.isShowRoot() ? 0 : 1);
    }

    /**
     * <p>Create a vertical line, spanning the cell height, at a given indentation level,
     * with a given style class.
     * @param x the x coordinate based on the indentation level for this line
     * @param styleClass the style class to be applied to this line
     * @return a {@link Path}
     */
    private Path getLine(double x, String styleClass) {
        Path line = new Path();
        double conceptTileHeight = treeCell.getHeight() - expandedHeight - loadingHeight;
        line.getElements().addAll(new MoveTo(x, 0), new LineTo(x, expandedHeight + conceptTileHeight + loadingHeight));
        line.getStyleClass().add(styleClass);
        return line;
    }

    /**
     * <p>Create a curved line, that goes from the top of the cell to the center, at a given indentation level,
     * with a given style class, if the cell is the last sibling, or else, add a vertical line to the bottom
     * of the cell.
     * @param x the x coordinate based on the indentation level for this line
     * @param isLastSibling if the treeItem for this cell is the last sibling
     * @param styleClass the style class to be applied to this line
     * @return a {@link Path}
     */
    private Path getCurvedLine(double x, boolean isLastSibling, String styleClass) {
        Path curvedLine = new Path();
        double conceptTileHeight = treeCell.getHeight() - expandedHeight - loadingHeight;
        if (isLastSibling) {
            curvedLine.getElements().addAll(
                    new MoveTo(x, 0), new LineTo(x, expandedHeight + conceptTileHeight / 2 - 5),
                    new ArcTo(5, 5, 90, x + 5, expandedHeight + conceptTileHeight / 2, false, false)
            );
        } else {
            curvedLine.getElements().addAll(
                    new MoveTo(x, 0), new LineTo(x, expandedHeight + conceptTileHeight + loadingHeight), new MoveTo(x, expandedHeight + conceptTileHeight / 2 - 5),
                    new ArcTo(5, 5, 90, x + 5, expandedHeight + conceptTileHeight / 2, false, false)
            );
        }
        curvedLine.getStyleClass().add(styleClass);
        return curvedLine;
    }
}
