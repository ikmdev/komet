package dev.ikm.komet.kview.controls.test;

import dev.ikm.tinkar.terms.KernelConcept;
import dev.ikm.komet.framework.Identicon;
import dev.ikm.komet.kview.controls.ComponentItem;
import dev.ikm.komet.kview.controls.ComponentItemNode;
import dev.ikm.komet.kview.controls.KLReadOnlyDiTreeControl;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.entity.graph.DiTreeEntity;
import dev.ikm.tinkar.entity.graph.adaptor.axiom.LogicalExpressionBuilder;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Path;
import javafx.scene.shape.StrokeType;
import javafx.scene.layout.HBox;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.api.FxToolkit;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.robot.Motion;
import org.testfx.util.WaitForAsyncUtils;

import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The hover definition peek of {@link KLReadOnlyDiTreeControl}: resting the pointer on a chip
 * opens the chip's concept definition in a popover, the chips in that popover open the next one,
 * and the chain closes on leaving, on Escape, or on the pinned popover's close button. A chip's
 * context menu and its definition never share the screen: a press on the chip closes the
 * definition, none opens while a menu is open, and a definition stays under a menu opened from a
 * chip inside it.
 *
 * <p>The tree is three concepts deep — the shown definition names A, A's definition names B,
 * B's names C, and C has none — resolved through the control's definition resolver alone; the
 * ephemeral store is only there so the term nids in the trees resolve.</p>
 */
@ExtendWith(ApplicationExtension.class)
class DiTreeDefinitionPeekUTestFX {

    private static final String POPOVER = ".ditree-peek-popover";
    private static final String PIN = ".ditree-peek-pin-button";
    private static final String CLOSE = ".ditree-peek-close-button";

    // Resolved once the store runs: a term nid asks the store.
    private static long A;
    private static long B;
    private static long C;

    private FxRobot robot = new FxRobot();
    private StackPane away;

    @BeforeAll
    static void startEphemeralStore() throws Exception {
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("ditree-peek-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        A = KernelConcept.ANONYMOUS_CONCEPT.nid();
        B = KernelConcept.ACTIVE_STATE.nid();
        C = KernelConcept.INACTIVE_STATE.nid();
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    @BeforeEach
    void setup() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            Map<Long, DiTreeEntity> definitions = Map.of(A, definitionNaming(B), B, definitionNaming(C));
            Map<Long, String> names = Map.of(A, "Concept A", B, "Concept B", C, "Concept C");

            KLReadOnlyDiTreeControl control = new KLReadOnlyDiTreeControl();
            control.setTitle("Definition");
            // No public id: the chip's glyph resolution stays off the (empty) store.
            control.setComponentItemResolver(nid -> new ComponentItem(names.get(nid),
                    Identicon.generateIdenticonImage(KernelConcept.ANONYMOUS_CONCEPT.publicId()), null, true));
            control.setDescriptionResolver(names::get);
            control.setDefinitionResolver(definitions::get);
            control.setValue(definitionNaming(A));

            // A landing spot for "the pointer left": top-right, clear of where the popovers
            // open (below the chips, from their left edge).
            away = new StackPane();
            away.setMinSize(150, 100);
            away.setMaxSize(150, 100);
            control.setPrefWidth(400);
            HBox root = new HBox(control, away);
            root.setAlignment(Pos.TOP_LEFT);
            stage.setScene(new Scene(root, 700, 600));
            stage.show();
        });
    }

    @AfterEach
    void cleanup() throws Exception {
        FxToolkit.cleanupStages();
    }

    /** {@code NecessarySet(And(ConceptAxiom(nid)))}, the seed shape the concept window writes. */
    private static DiTreeEntity definitionNaming(long conceptNid) {
        LogicalExpressionBuilder builder = new LogicalExpressionBuilder();
        builder.NecessarySet(builder.And(builder.ConceptAxiom(conceptNid)));
        return switch (builder.build().sourceGraph()) {
            case DiTreeEntity tree -> tree;
            case DiTreeEntity.Builder treeBuilder -> treeBuilder.build();
            default -> throw new IllegalStateException("Unexpected source graph type");
        };
    }

    @Test
    @DisplayName("Resting on a chip opens its definition; leaving closes it")
    void hoverOpensAndLeavingCloses() throws Exception {
        robot.moveTo(chip("Concept A"));
        awaitPopovers(1);
        assertFalse(robot.from(popovers().iterator().next()).lookup(".ditree-readonly-indicator").query().isVisible(),
                "the popover frames the definition; the READ-ONLY marker stays out of it");
        Path frame = robot.lookup(".popover .border").queryAs(Path.class);
        assertEquals(Color.web("#b8c1d0"), frame.getStroke(), "the frame carries the peek outline");
        assertEquals(StrokeType.INSIDE, frame.getStrokeType());
        // The skin's content pane must not paint over that inside stroke (komet.css paints
        // every ".content" white; the peek's stylesheet takes it back to transparent).
        Region content = robot.lookup(".popover > .content").queryAs(Region.class);
        assertTrue(content.getBackground().getFills().stream()
                        .allMatch(fill -> Color.TRANSPARENT.equals(fill.getFill())),
                "the popover content pane stays transparent over the frame");

        robot.moveTo(away);
        awaitPopovers(0);
    }

    @Test
    @DisplayName("A chip inside the popover opens the next definition, and the chain stays while the pointer is in it")
    void chipsInsideThePopoverPeekToo() throws Exception {
        robot.moveTo(chip("Concept A"));
        awaitPopovers(1);

        moveIntoPopover(chip("Concept B"));
        awaitPopovers(2);

        // C has no definition: nothing more opens, and the two open ones stay.
        moveIntoPopover(chip("Concept C"));
        WaitForAsyncUtils.sleep(1200, TimeUnit.MILLISECONDS);
        assertEquals(2, popovers().size());

        robot.moveTo(away);
        awaitPopovers(0);
    }

    @Test
    @DisplayName("Escape closes the deepest popover of the chain")
    void escapeClosesTheDeepestPopover() throws Exception {
        robot.moveTo(chip("Concept A"));
        awaitPopovers(1);
        moveIntoPopover(chip("Concept B"));
        awaitPopovers(2);

        robot.press(KeyCode.ESCAPE).release(KeyCode.ESCAPE);
        awaitPopovers(1);
        assertTrue(chip("Concept B").getScene().getWindow().isShowing(),
                "the outer popover, holding chip B, is the one left");
    }

    @Test
    @DisplayName("A pinned popover stays after the pointer leaves, until its close button")
    void pinnedPopoverStaysUntilClosed() throws Exception {
        robot.moveTo(chip("Concept A"));
        awaitPopovers(1);

        moveIntoPopover(robot.lookup(PIN).query());
        robot.clickOn(PIN);
        assertTrue(robot.lookup(PIN).queryAs(ToggleButton.class).isSelected());
        robot.moveTo(away);
        WaitForAsyncUtils.sleep(1000, TimeUnit.MILLISECONDS);
        assertEquals(1, popovers().size());

        robot.clickOn(CLOSE);
        awaitPopovers(0);
    }

    @Test
    @DisplayName("A press on a chip closes its definition, and it stays closed while the pointer rests there")
    void pressOnTheChipClosesItsDefinition() throws Exception {
        Node chip = chip("Concept A");
        robot.moveTo(chip);
        awaitPopovers(1);

        // The pointer does not move: the chip stays hovered, which alone kept the popover open.
        robot.clickOn(chip);
        awaitPopovers(0);
        WaitForAsyncUtils.sleep(1200, TimeUnit.MILLISECONDS);
        assertEquals(0, popovers().size(), "a press is not a new hover");
    }

    @Test
    @DisplayName("No definition opens over a chip's context menu, and the next hover opens one again")
    void noDefinitionOpensWhileAMenuIsOpen() throws Exception {
        Node chip = chip("Concept A");
        rightClickOn(chip);
        awaitMenu(true);
        awaitPopovers(0);

        // The menu hangs from the pointer, down and to the right. Leaving the chip and coming
        // back to its left end is a new hover, on the chip and clear of the menu.
        robot.moveTo(away);
        robot.moveTo(chip, Pos.CENTER_LEFT, new Point2D(6, 0), Motion.DEFAULT);
        WaitForAsyncUtils.sleep(1200, TimeUnit.MILLISECONDS);
        assertTrue(chip.isHover(), "the pointer rests on the chip");
        assertTrue(menuShowing(), "the menu is still open");
        assertEquals(0, popovers().size(), "no definition opens over the menu");

        robot.press(KeyCode.ESCAPE).release(KeyCode.ESCAPE);
        awaitMenu(false);
        robot.moveTo(away);
        robot.moveTo(chip);
        awaitPopovers(1);
    }

    @Test
    @DisplayName("A menu opened from a chip inside a definition keeps that definition open under it")
    void menuFromAChipInsideADefinitionKeepsItOpen() throws Exception {
        robot.moveTo(chip("Concept A"));
        awaitPopovers(1);
        // Chip B is looked up once, while A's definition is the only one open. B's own definition
        // shows B again, as its root chip, so a lookup by name after it has opened can give that
        // chip instead: one in another popover, which the pointer would have to travel to.
        Node chipB = chip("Concept B");
        moveIntoPopover(chipB);

        // Chip B's own definition may have opened by now; the press closes it either way.
        rightClickOn(chipB);
        awaitMenu(true);
        awaitPopovers(1);

        // In the menu the pointer is on neither chip A nor its popover. The popover owns the
        // menu, so a popover that left after its grace would take the menu with it.
        Node menu = robot.lookup(".context-menu").query();
        robot.moveTo(menu);
        WaitForAsyncUtils.sleep(1200, TimeUnit.MILLISECONDS);
        assertTrue(menuShowing(), "the menu is still open");
        assertEquals(1, popovers().size(), "the definition the menu was opened from is still there");

        // With the menu gone and the pointer elsewhere, the definition leaves as after any hover.
        // The menu is hidden by hand: on the headless screen of these tests a press elsewhere
        // does not close a menu that hangs from a popover.
        robot.moveTo(away);
        robot.interact(() -> menus().forEach(ContextMenu::hide));
        awaitMenu(false);
        awaitPopovers(0);
    }

    /**
     * Moves the pointer from the chip it rests on to a node in that chip's popover: down into the
     * popover, then across. That way is off the chip and the popover only for the gap under the
     * chip. The straight line also runs beside the popover's arrow, over neither of them, for up
     * to a third of its steps, and on a slow machine that lasted longer than the grace before
     * the popover hides.
     */
    private void moveIntoPopover(Node target) {
        robot.moveTo(target, Motion.VERTICAL_FIRST);
    }

    /**
     * A right-click at the middle of a node: the press of the secondary button, the request for a
     * menu, the release. The request is raised by hand: the robot's right click does not raise it.
     */
    private void rightClickOn(Node node) {
        robot.moveTo(node);
        robot.press(MouseButton.SECONDARY);
        Bounds bounds = node.getBoundsInLocal();
        Point2D onScreen = node.localToScreen(bounds.getCenterX(), bounds.getCenterY());
        robot.interact(() -> Event.fireEvent(node, new ContextMenuEvent(ContextMenuEvent.CONTEXT_MENU_REQUESTED,
                bounds.getCenterX(), bounds.getCenterY(), onScreen.getX(), onScreen.getY(), false, null)));
        robot.release(MouseButton.SECONDARY);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private Node chip(String name) {
        return robot.lookup(node -> node instanceof ComponentItemNode item
                && name.equals(item.getComponentItem().getText())).query();
    }

    private Set<Node> popovers() {
        return robot.lookup(POPOVER).queryAll();
    }

    private void awaitPopovers(int count) throws Exception {
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> popovers().size() == count);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private List<ContextMenu> menus() {
        return robot.listWindows().stream()
                .filter(window -> window instanceof ContextMenu && window.isShowing())
                .map(ContextMenu.class::cast)
                .toList();
    }

    private boolean menuShowing() {
        return !menus().isEmpty();
    }

    private void awaitMenu(boolean showing) throws Exception {
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> menuShowing() == showing);
        WaitForAsyncUtils.waitForFxEvents();
    }
}
