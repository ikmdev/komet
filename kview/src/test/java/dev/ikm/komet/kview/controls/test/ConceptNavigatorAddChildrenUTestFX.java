package dev.ikm.komet.kview.controls.test;

import dev.ikm.komet.kview.controls.ConceptNavigatorUtils;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.api.FxToolkit;
import org.testfx.framework.junit5.ApplicationExtension;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Children that reach a tree item after it was expanded, as the concept navigator's do, added with
 * {@link ConceptNavigatorUtils#addChildren}.
 * <pre>
 *   root
 *   ├─ branch    expanded, gets the children
 *   └─ after
 * </pre>
 */
@ExtendWith(ApplicationExtension.class)
class ConceptNavigatorAddChildrenUTestFX {

    /** Not final: TestFX sets this field by reflection, and the JDK warns on stderr when a final field is set that way. */
    private FxRobot robot = new FxRobot();
    private TreeView<String> tree;
    private TreeItem<String> branch;
    private TreeItem<String> after;
    /** How many times the tree asked a child whether it is a leaf, which it does to count the rows before another. */
    private long leafChecks;

    @BeforeEach
    void setup() throws Exception {
        FxToolkit.registerPrimaryStage();
        robot.interact(() -> {
            branch = new TreeItem<>("branch");
            branch.setExpanded(true);
            after = new TreeItem<>("after");
            TreeItem<String> root = new TreeItem<>("root");
            root.getChildren().add(branch);
            root.getChildren().add(after);
            root.setExpanded(true);
            tree = new TreeView<>(root);
        });
    }

    @Test
    void theTreeDoesNotWalkTheSiblingsAgainForEveryChildAdded() {
        int count = 2_000;
        List<TreeItem<String>> children = IntStream.range(0, count)
                .<TreeItem<String>>mapToObj(index -> new TreeItem<>("child " + index) {
                    @Override
                    public boolean isLeaf() {
                        leafChecks++;
                        return true;
                    }
                })
                .toList();

        robot.interact(() -> {
            ConceptNavigatorUtils.addChildren(branch, children);

            // Added straight to the expanded item, each child is checked once for every child after it:
            // two million checks for these 2,000, and half a minute of frozen window for a branch of 40,000.
            assertTrue(leafChecks <= 10L * count, leafChecks + " leaf checks for " + count + " children");
            assertTrue(branch.isExpanded());
            assertEquals(count, branch.getChildren().size());
            assertEquals(count + 3, tree.getExpandedItemCount());
        });
    }

    @Test
    void theSelectedAndFocusedRowBelowTheBranchMovesDownWithItsItem() {
        robot.interact(() -> {
            tree.getSelectionModel().select(after);
            assertEquals(2, tree.getSelectionModel().getSelectedIndex());

            ConceptNavigatorUtils.addChildren(branch, children(3));

            assertSame(after, tree.getSelectionModel().getSelectedItem());
            assertEquals(5, tree.getSelectionModel().getSelectedIndex());
            assertSame(after, tree.getFocusModel().getFocusedItem());
        });
    }

    @Test
    void aCollapsedItemStaysCollapsed() {
        robot.interact(() -> {
            branch.setExpanded(false);

            ConceptNavigatorUtils.addChildren(branch, children(3));

            assertFalse(branch.isExpanded());
            assertEquals(3, branch.getChildren().size());
            assertEquals(3, tree.getExpandedItemCount());
        });
    }

    private static List<TreeItem<String>> children(int count) {
        return IntStream.range(0, count).mapToObj(index -> new TreeItem<>("child " + index)).toList();
    }
}
