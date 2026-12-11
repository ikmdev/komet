package dev.ikm.komet.kview.controls.test;

import dev.ikm.komet.framework.Identicon;
import dev.ikm.komet.kview.controls.ComponentItem;
import dev.ikm.komet.kview.controls.ComponentItemNode;
import dev.ikm.komet.kview.controls.ControlSceneStylesheets;
import dev.ikm.komet.kview.controls.KLComponentControl;
import dev.ikm.komet.kview.controls.KLDiTreeControl;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.entity.graph.DiTreeEntity;
import dev.ikm.tinkar.entity.graph.adaptor.axiom.LogicalExpressionBuilder;
import dev.ikm.tinkar.terms.EntityFacade;
import dev.ikm.tinkar.terms.KernelConcept;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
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
import org.testfx.util.WaitForAsyncUtils;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The search a click on a chip of {@link KLDiTreeControl} opens in place of the chip. The search is
 * a replacement begun and not made: nothing of the value has changed, and a person who opened it
 * without meaning to must find the way back. So the search says which concept it replaces, a ✕ is
 * drawn beside it for as long as it is open, and the chip comes back by that ✕, by Escape, by the
 * cursor leaving the search, by a press elsewhere in the tree, and by Undo, which closes the search
 * before it takes back an applied edit.
 *
 * <p>Not shown here: a window that goes behind another one takes the keys from the search without
 * the cursor moving, and the search must stay open. The headless screen never takes the keys from a
 * window, whether another window asks for them or the window is hidden.</p>
 *
 * <p>The definition under test is {@code Necessary(And(is-a A, is-a B))}. The window has a text
 * field and an Undo button of its own beside the tree, as a tool that hosts the tree has: both take
 * the cursor when they are pressed.</p>
 */
@ExtendWith(ApplicationExtension.class)
class DiTreeChipSearchUTestFX {

    private static final UUID NECESSARY = UUID.fromString("7a1c7a2e-0000-4000-8000-000000000001");
    private static final UUID IS_A_1 = UUID.fromString("7a1c7a2e-0000-4000-8000-000000000002");
    private static final UUID IS_A_2 = UUID.fromString("7a1c7a2e-0000-4000-8000-000000000003");

    private static final String REPLACES_A = "Search for a concept to replace Concept A";
    private static final String REPLACES_B = "Search for a concept to replace Concept B";

    private static long A;
    private static long B;
    private static long C;

    private FxRobot robot = new FxRobot();
    private KLDiTreeControl control;
    private TextField hostField;
    private Button hostUndo;
    private final List<Boolean> hostUndone = new ArrayList<>();
    private DiTreeEntity original;

    @BeforeAll
    static void startEphemeralStore() throws Exception {
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("ditree-chip-search-test").toFile());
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
            Map<Long, String> names = Map.of(A, "Concept A", B, "Concept B", C, "Concept C");
            control = new KLDiTreeControl();
            control.setTitle("Definition");
            control.setComponentItemResolver(nid -> new ComponentItem(names.getOrDefault(nid, "Concept"),
                    Identicon.generateIdenticonImage(KernelConcept.ANONYMOUS_CONCEPT.publicId()), null, true));
            control.setDescriptionResolver(nid -> names.getOrDefault(nid, "Concept"));
            control.setComponentSlotFactory(() -> {
                KLComponentControl search = new KLComponentControl();
                search.completerProperty().set(typed -> List.of());
                search.setComponentNameRenderer(entity -> names.getOrDefault((long) entity.nid(), "Concept"));
                return search;
            });
            original = definition();
            control.setValue(original);
            hostField = new TextField();
            hostField.setId("host-field");
            hostUndo = new Button("Undo");
            hostUndo.setId("host-undo");
            hostUndo.setOnAction(e -> hostUndone.add(control.undo()));
            // The scene is set up as a Komet window sets its scene up: kview's stylesheet, which names
            // the colors the search's own stylesheet uses, then the stylesheets of kview's controls.
            Scene scene = new Scene(new VBox(8, new HBox(8, hostField, hostUndo), control), 700, 500);
            scene.getStylesheets().add(ControlSceneStylesheets.class
                    .getResource("/dev/ikm/komet/kview/mvvm/view/kview.css").toExternalForm());
            ControlSceneStylesheets.install(scene);
            stage.setScene(scene);
            stage.show();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @AfterEach
    void cleanup() throws Exception {
        FxToolkit.cleanupStages();
    }

    private static DiTreeEntity definition() {
        LogicalExpressionBuilder builder = new LogicalExpressionBuilder();
        builder.NecessarySet(NECESSARY, builder.And(
                builder.ConceptAxiom(IS_A_1, A),
                builder.ConceptAxiom(IS_A_2, B)));
        return switch (builder.build().sourceGraph()) {
            case DiTreeEntity tree -> tree;
            case DiTreeEntity.Builder treeBuilder -> treeBuilder.build();
            default -> throw new IllegalStateException("Unexpected source graph type");
        };
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        return WaitForAsyncUtils.asyncFx(work).get();
    }

    /** The chip of a concept in the tree, or null while its search stands in its place. */
    private ComponentItemNode chip(String name) throws Exception {
        return onFx(() -> control.lookupAll(".component-item").stream()
                .filter(ComponentItemNode.class::isInstance)
                .map(ComponentItemNode.class::cast)
                .filter(item -> item.getComponentItem() != null && name.equals(item.getComponentItem().getText()))
                .findFirst().orElse(null));
    }

    private int searchesOpen() throws Exception {
        return onFx(() -> control.lookupAll(".ditree-chip-search").size());
    }

    private KLComponentControl search() throws Exception {
        return onFx(() -> (KLComponentControl) control.lookup(".ditree-chip-search .ditree-slot"));
    }

    private TextField searchField() throws Exception {
        return onFx(() -> (TextField) control.lookup(".ditree-chip-search .concept-text-field"));
    }

    private Button closeButton() throws Exception {
        return onFx(() -> (Button) control.lookup(".ditree-chip-search .ditree-chip-search-keep"));
    }

    private Label prompt() throws Exception {
        return onFx(() -> (Label) control.lookup(".ditree-chip-search .search-prompt"));
    }

    /** Opens the search of a chip by the click a person makes, and waits for the cursor to be in it. */
    private void openSearchOf(String name) throws Exception {
        robot.clickOn(chip(name));
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(onFx(control::isChipSearchOpen), "a click on the chip opens its search");
        TextField field = searchField();
        assertNotNull(field);
        assertTrue(onFx(field::isFocused), "and the cursor is in it");
    }

    /** Replaces a chip's concept by its search, as choosing a concept in the search does. */
    private void replace(String name, EntityFacade with) throws Exception {
        openSearchOf(name);
        KLComponentControl search = search();
        onFx(() -> {
            search.setEntity(with);
            return null;
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    private void assertClosedWithChipBack(String name, Parent row, int index, ComponentItemNode chip) throws Exception {
        assertFalse(onFx(control::isChipSearchOpen), "the search is closed");
        assertEquals(0, searchesOpen());
        assertSame(chip, chip(name), "the chip is back");
        assertSame(row, onFx(chip::getParent), "in its row");
        assertEquals(index, (int) onFx(() -> row.getChildrenUnmodifiable().indexOf(chip)), "at its place");
    }

    @Test
    @DisplayName("A click on a chip opens its search, which says what it replaces and shows its ✕ at once")
    void aClickOpensTheSearchWithItsCloseButtonAndWhatItReplaces() throws Exception {
        assertFalse(onFx(control::isChipSearchOpen));
        assertFalse(onFx(control::canUndo));

        openSearchOf("Concept A");

        assertEquals(1, searchesOpen());
        assertNull(chip("Concept A"), "the search stands in place of the chip");
        assertNotNull(chip("Concept B"), "the other chip is as it was");
        assertSame(original, onFx(control::getValue), "nothing of the value has changed");

        // The ✕ is drawn without the pointer on it: the pointer is on the search field.
        Button close = closeButton();
        assertNotNull(close);
        assertTrue(onFx(() -> close.isVisible() && close.getWidth() >= 22 && close.getHeight() >= 22),
                "the ✕ is drawn, in a target of at least 22 by 22");
        assertFalse(onFx(close::isHover));
        assertEquals("Keep Concept A", onFx(() -> close.getTooltip().getText()));

        // What the search replaces stays in view while the cursor is in the empty search.
        Label prompt = prompt();
        assertEquals(REPLACES_A, onFx(prompt::getText));
        assertTrue(onFx(prompt::isVisible), "the prompt is in view with the cursor in the search");
        robot.write("x");
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(onFx(prompt::isVisible), "and goes with the first character");

        assertTrue(onFx(control::canUndo), "an open search is something Undo takes back");
    }

    @Test
    @DisplayName("The ✕ closes the search and puts the chip back; the keys stay in the tree")
    void theCloseButtonPutsTheChipBack() throws Exception {
        ComponentItemNode chip = chip("Concept A");
        Parent row = onFx(chip::getParent);
        int index = onFx(() -> row.getChildrenUnmodifiable().indexOf(chip));
        openSearchOf("Concept A");

        robot.clickOn(closeButton());
        WaitForAsyncUtils.waitForFxEvents();

        assertClosedWithChipBack("Concept A", row, index, chip);
        assertSame(original, onFx(control::getValue));
        assertFalse(onFx(control::canUndo), "closing a search is no edit to undo");
        assertSame(control, onFx(() -> control.getScene().getFocusOwner()), "the keys are in the tree");
    }

    @Test
    @DisplayName("Escape closes the search and puts the chip back")
    void escapePutsTheChipBack() throws Exception {
        ComponentItemNode chip = chip("Concept A");
        Parent row = onFx(chip::getParent);
        int index = onFx(() -> row.getChildrenUnmodifiable().indexOf(chip));
        openSearchOf("Concept A");
        robot.write("xy");

        robot.push(KeyCode.ESCAPE);
        WaitForAsyncUtils.waitForFxEvents();

        assertClosedWithChipBack("Concept A", row, index, chip);
        assertSame(original, onFx(control::getValue));
        assertSame(control, onFx(() -> control.getScene().getFocusOwner()), "the keys are in the tree");
    }

    @Test
    @DisplayName("The cursor leaving the search for another field closes it, with or without typed text")
    void theCursorLeavingForAnotherFieldPutsTheChipBack() throws Exception {
        ComponentItemNode chip = chip("Concept A");
        Parent row = onFx(chip::getParent);
        int index = onFx(() -> row.getChildrenUnmodifiable().indexOf(chip));

        openSearchOf("Concept A");
        robot.clickOn(hostField);
        WaitForAsyncUtils.waitForFxEvents();
        assertClosedWithChipBack("Concept A", row, index, chip);
        assertTrue(onFx(hostField::isFocused), "the cursor is where the person put it");

        openSearchOf("Concept A");
        robot.write("heart");
        robot.clickOn(hostField);
        WaitForAsyncUtils.waitForFxEvents();
        assertClosedWithChipBack("Concept A", row, index, chip);
        assertSame(original, onFx(control::getValue), "text typed and not chosen changes nothing");
    }

    @Test
    @DisplayName("A press elsewhere in the tree closes the search, though it moves no cursor")
    void aPressElsewhereInTheTreePutsTheChipBack() throws Exception {
        ComponentItemNode chip = chip("Concept A");
        Parent row = onFx(chip::getParent);
        int index = onFx(() -> row.getChildrenUnmodifiable().indexOf(chip));
        openSearchOf("Concept A");

        robot.clickOn(".ditree-clause-label");
        WaitForAsyncUtils.waitForFxEvents();

        assertClosedWithChipBack("Concept A", row, index, chip);
        assertSame(original, onFx(control::getValue));
    }

    @Test
    @DisplayName("A click on another chip moves the search to it: one search is open at a time")
    void aClickOnAnotherChipMovesTheSearch() throws Exception {
        ComponentItemNode chipA = chip("Concept A");
        Parent row = onFx(chipA::getParent);
        int index = onFx(() -> row.getChildrenUnmodifiable().indexOf(chipA));
        openSearchOf("Concept A");

        openSearchOf("Concept B");

        assertEquals(1, searchesOpen());
        assertSame(chipA, chip("Concept A"), "the first chip is back");
        assertEquals(index, (int) onFx(() -> row.getChildrenUnmodifiable().indexOf(chipA)));
        assertNull(chip("Concept B"));
        Label prompt = prompt();
        Button close = closeButton();
        assertEquals(REPLACES_B, onFx(prompt::getText));
        assertEquals("Keep Concept B", onFx(() -> close.getTooltip().getText()));
    }

    @Test
    @DisplayName("A concept chosen in the search replaces the chip's; the same concept again puts the chip back")
    void aChosenConceptReplacesTheChips() throws Exception {
        replace("Concept A", KernelConcept.INACTIVE_STATE);

        assertFalse(onFx(control::isChipSearchOpen));
        assertEquals(0, searchesOpen());
        DiTreeEntity replaced = onFx(control::getValue);
        assertNotEquals(original, replaced);
        assertNotNull(chip("Concept C"));
        assertNull(chip("Concept A"));
        assertTrue(onFx(control::canUndo));

        // The same concept again is no change: nothing is drawn anew, and the chip comes back.
        ComponentItemNode chipB = chip("Concept B");
        replace("Concept B", KernelConcept.ACTIVE_STATE);
        assertFalse(onFx(control::isChipSearchOpen));
        assertEquals(0, searchesOpen());
        assertSame(chipB, chip("Concept B"));
        assertEquals(replaced, onFx(control::getValue));
    }

    @Test
    @DisplayName("Undo closes an open search before it takes back an applied edit")
    void undoClosesTheSearchBeforeItTakesBackAnEdit() throws Exception {
        replace("Concept A", KernelConcept.INACTIVE_STATE);
        DiTreeEntity replaced = onFx(control::getValue);
        ComponentItemNode chipB = chip("Concept B");
        openSearchOf("Concept B");

        assertTrue(onFx(control::undo));
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(onFx(control::isChipSearchOpen), "the first Undo closes the search");
        assertSame(chipB, chip("Concept B"));
        assertSame(replaced, onFx(control::getValue), "and leaves the applied edit alone");
        assertTrue(onFx(control::canUndo));

        assertTrue(onFx(control::undo));
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(original, onFx(control::getValue), "the second Undo takes the edit back");
        assertFalse(onFx(control::canUndo));
    }

    @Test
    @DisplayName("An Undo button that takes the cursor as it is pressed closes the search and undoes no edit")
    void anUndoButtonThatTakesTheCursorOnlyClosesTheSearch() throws Exception {
        replace("Concept A", KernelConcept.INACTIVE_STATE);
        DiTreeEntity replaced = onFx(control::getValue);
        ComponentItemNode chipB = chip("Concept B");
        openSearchOf("Concept B");

        // The press takes the cursor out of the search, which closes it; the release is the Undo.
        robot.clickOn(hostUndo);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(List.of(true), hostUndone, "the button's Undo arrived, and had something to take back");
        assertFalse(onFx(control::isChipSearchOpen));
        assertSame(chipB, chip("Concept B"));
        assertSame(replaced, onFx(control::getValue), "the click that closed the search undid no edit");

        // The next click on it is an Undo of its own.
        robot.clickOn(hostUndo);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(List.of(true, true), hostUndone);
        assertEquals(original, onFx(control::getValue));
    }

    @Test
    @DisplayName("A search closed by leaving it, then Undo: the Undo is a step of its own")
    void undoAfterTheSearchWasLeftTakesBackTheEdit() throws Exception {
        replace("Concept A", KernelConcept.INACTIVE_STATE);
        openSearchOf("Concept B");
        robot.clickOn(hostField);
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(onFx(control::isChipSearchOpen));

        robot.clickOn(hostUndo);
        WaitForAsyncUtils.waitForFxEvents();

        assertEquals(List.of(true), hostUndone);
        assertEquals(original, onFx(control::getValue), "the chip was back before Undo was pressed");
    }

    @Test
    @DisplayName("Undo's key in the search takes back what was typed, then closes the search")
    void undoKeyInTheSearchTakesBackTypingThenClosesIt() throws Exception {
        replace("Concept A", KernelConcept.INACTIVE_STATE);
        DiTreeEntity replaced = onFx(control::getValue);
        ComponentItemNode chipB = chip("Concept B");
        openSearchOf("Concept B");
        TextField field = searchField();
        robot.write("ab");
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals("ab", onFx(field::getText));

        robot.push(KeyCode.SHORTCUT, KeyCode.Z);
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(onFx(control::isChipSearchOpen), "the key is the text field's while it has typing to take back");
        assertNotEquals("ab", onFx(field::getText));

        for (int presses = 0; presses < 5 && onFx(control::isChipSearchOpen); presses++) {
            robot.push(KeyCode.SHORTCUT, KeyCode.Z);
            WaitForAsyncUtils.waitForFxEvents();
        }
        assertFalse(onFx(control::isChipSearchOpen), "with no typing left to take back, the key closes the search");
        assertSame(chipB, chip("Concept B"));
        assertSame(replaced, onFx(control::getValue), "and the applied edit is as it was");

        // The keys are in the tree now: the next press is the tree's Undo.
        robot.push(KeyCode.SHORTCUT, KeyCode.Z);
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(original, onFx(control::getValue));
    }

    @Test
    @DisplayName("A host can close the search, and a change of the value from outside takes it away")
    void aHostCanCloseTheSearch() throws Exception {
        List<Boolean> seen = new ArrayList<>();
        onFx(() -> control.chipSearchOpenProperty().subscribe((was, open) -> seen.add(open)));
        ComponentItemNode chip = chip("Concept A");
        openSearchOf("Concept A");

        assertTrue(onFx(control::closeChipSearch));
        assertSame(chip, chip("Concept A"));
        assertFalse(onFx(control::closeChipSearch), "nothing is open to close");
        assertEquals(List.of(true, false), seen);

        openSearchOf("Concept B");
        onFx(() -> {
            control.setValue(definition());
            control.setValue(null);
            return null;
        });
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(onFx(control::isChipSearchOpen), "the rows were drawn anew");
        assertFalse(onFx(control::canUndo));
        assertEquals(List.of(true, false, true, false), seen);
    }

    @Test
    @DisplayName("A host's Undo button, which asks canUndo() and never reads the property, hears every change")
    void aListenerThatNeverReadsThePropertyHearsEveryChange() throws Exception {
        // Nothing else in this test reads the property: a property that tells of a change only to
        // those who read it since the last one would fall silent after the first.
        List<Boolean> canUndoHeard = new ArrayList<>();
        onFx(() -> control.chipSearchOpenProperty().subscribe(() -> canUndoHeard.add(control.canUndo())));

        robot.clickOn(chip("Concept A"));
        WaitForAsyncUtils.waitForFxEvents();
        robot.push(KeyCode.ESCAPE);
        WaitForAsyncUtils.waitForFxEvents();
        robot.clickOn(chip("Concept B"));
        WaitForAsyncUtils.waitForFxEvents();
        robot.push(KeyCode.ESCAPE);
        WaitForAsyncUtils.waitForFxEvents();

        assertEquals(List.of(true, false, true, false), canUndoHeard);
    }
}
