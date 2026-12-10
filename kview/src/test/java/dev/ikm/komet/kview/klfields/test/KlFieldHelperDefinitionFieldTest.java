package dev.ikm.komet.kview.klfields.test;

import dev.ikm.komet.framework.observable.ObservableEntityHandle;
import dev.ikm.komet.framework.observable.ObservableField;
import dev.ikm.komet.framework.view.ObservableViewNoOverride;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.controls.KLDiTreeControl;
import dev.ikm.komet.kview.controls.KLReadOnlyDiTreeControl;
import dev.ikm.komet.kview.controls.skin.KLDiTreeControlSkin;
import dev.ikm.komet.kview.klfields.KlFieldHelper;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.coordinate.Coordinates;
import dev.ikm.tinkar.coordinate.logic.LogicCoordinateRecord;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.EntityService;
import dev.ikm.tinkar.entity.FieldRecord;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.terms.KernelConcept;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Labeled;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * What the field helper gives for a definition's tree field: the EL++ editor for the stated
 * definition, and the read-only tree for the inferred one.
 *
 * <p>Each field is drawn on a stage under the headless toolkit, so nothing appears on a screen,
 * and left under {@code target/definition-field} as a picture and as its scene written out row by
 * row. The two were compared before and after the editor of a tree field came to be found by its
 * pattern (IKE-Network/ike-issues#1445), where the helper once tested for the stated definition
 * alone: the stated definition's editor is drawn the same.
 */
class KlFieldHelperDefinitionFieldTest {

    private static final File STARTER_DATA = new File("target/data", "ike-starter-set-reasoned-pb.zip");
    private static final Path DRAWN = Path.of("target", "definition-field");
    private static boolean fxReady;

    @BeforeAll
    static void start() throws Exception {
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("definition-field-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        assertTrue(STARTER_DATA.exists(), "Starter data must be at " + STARTER_DATA.getAbsolutePath());
        assertTrue(new LoadEntitiesFromProtobufFile(STARTER_DATA).compute().getTotalCount() > 0);
        selectHeadlessFx();
        try {
            CompletableFuture<Boolean> started = new CompletableFuture<>();
            Platform.startup(() -> started.complete(true));
            fxReady = started.get(10, TimeUnit.SECONDS);
        } catch (IllegalStateException alreadyStarted) {
            fxReady = true;
        } catch (Throwable cannotStart) {
            fxReady = false;
        }
        // The test hides each stage it shows; the toolkit is to outlive the last of them.
        Platform.setImplicitExit(false);
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    /** Monocle's headless platform, when it is on the class path: no window reaches a screen. */
    private static void selectHeadlessFx() {
        try {
            Class.forName("com.sun.glass.ui.monocle.MonoclePlatformFactory");
        } catch (ClassNotFoundException noMonocle) {
            return;
        }
        System.setProperty("glass.platform", "Monocle");
        System.setProperty("monocle.platform", "Headless");
        System.setProperty("prism.order", "sw");
        System.setProperty("prism.text", "t2k");
        System.setProperty("java.awt.headless", "true");
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(work.call());
            } catch (Throwable failure) {
                result.completeExceptionally(failure);
            }
        });
        try {
            return result.get(30, TimeUnit.SECONDS);
        } catch (TimeoutException stuck) {
            // Say where the FX thread is, so a hang names its cause.
            StringBuilder where = new StringBuilder("The FX thread did not finish the work in 30 s; it is at:");
            Thread.getAllStackTraces().forEach((thread, stack) -> {
                if (thread.getName().contains("JavaFX Application Thread")) {
                    for (StackTraceElement frame : stack) {
                        where.append("\n    ").append(frame);
                    }
                }
            });
            throw new AssertionError(where.toString(), stuck);
        }
    }

    /** The semantic of a pattern on a concept: its stated or its inferred definition. */
    private static long definitionOf(long conceptNid, long patternNid) {
        List<Long> found = new ArrayList<>();
        EntityService.get().forEachSemanticForComponentOfPattern(conceptNid, patternNid,
                semantic -> found.add(semantic.nid()));
        assertEquals(1, found.size(), "the concept has one definition of the pattern");
        return found.getFirst();
    }

    /**
     * Asks the field helper for a definition's tree field, as a window that shows the semantic
     * asks, shows it on a stage, and leaves its picture and its rows under {@code target}.
     */
    private static Region draw(ViewProperties viewProperties, long semanticNid, String name) throws Exception {
        Stage[] shown = new Stage[1];
        Region region = onFx(() -> {
            ObservableField<?> field = ObservableEntityHandle
                    .getSemanticSnapshotOrThrow(semanticNid, viewProperties.calculator())
                    .getLatestFields().get().get(0);
            Region made = KlFieldHelper.createReadOnlyKlField((FieldRecord<?>) field.field(), field, viewProperties,
                    null, UUID.randomUUID());
            Stage stage = new Stage();
            stage.setScene(new Scene(new StackPane(made), 700, 420));
            stage.show();
            shown[0] = stage;
            return made;
        });
        // A few pulses, so the first layout has settled before the picture is taken.
        for (int pulse = 0; pulse < 5; pulse++) {
            Thread.sleep(100);
            onFx(() -> null);
        }
        Files.createDirectories(DRAWN);
        onFx(() -> {
            WritableImage image = shown[0].getScene().snapshot(null);
            int width = (int) image.getWidth();
            int height = (int) image.getHeight();
            int[] pixels = new int[width * height];
            image.getPixelReader().getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
            BufferedImage picture = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            picture.setRGB(0, 0, width, height, pixels, 0, width);
            ImageIO.write(picture, "png", DRAWN.resolve(name + ".png").toFile());
            StringBuilder rows = new StringBuilder();
            write(made(shown[0]), 0, rows);
            Files.writeString(DRAWN.resolve(name + ".txt"), rows, StandardCharsets.UTF_8);
            shown[0].hide();
            return null;
        });
        return region;
    }

    private static Node made(Stage stage) {
        return stage.getScene().getRoot().getChildrenUnmodifiable().getFirst();
    }

    /** Writes a node and everything in it, one row each: what it is, how it is styled, what it says, where it is. */
    private static void write(Node node, int depth, StringBuilder rows) {
        rows.append("  ".repeat(depth)).append(node.getClass().getSimpleName().isEmpty()
                ? node.getClass().getName() : node.getClass().getSimpleName());
        rows.append(' ').append(node.getStyleClass());
        if (node instanceof Labeled labeled && labeled.getText() != null && !labeled.getText().isEmpty()) {
            rows.append(" \"").append(labeled.getText()).append('"');
        }
        if (node instanceof Text text && !text.getText().isEmpty()) {
            rows.append(" \"").append(text.getText()).append('"');
        }
        rows.append(String.format(" %.0fx%.0f at %.0f,%.0f", node.getLayoutBounds().getWidth(),
                node.getLayoutBounds().getHeight(), node.getLayoutX(), node.getLayoutY()));
        if (!node.isVisible()) {
            rows.append(" hidden");
        }
        if (!node.isManaged()) {
            rows.append(" unmanaged");
        }
        if (node.isDisabled()) {
            rows.append(" disabled");
        }
        rows.append('\n');
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                write(child, depth + 1, rows);
            }
        }
    }

    @Test
    @DisplayName("The stated definition's field is the EL++ editor; the inferred definition's is read-only")
    void theStatedDefinitionIsEditedAndTheInferredOneOnlyShown() throws Exception {
        assumeTrue(fxReady, "JavaFX toolkit unavailable");
        ViewProperties viewProperties = new ObservableViewNoOverride(Coordinates.View.DefaultView(),
                "definition field view").makeOverridableViewProperties("definition field");
        ViewCalculator view = viewProperties.calculator();
        LogicCoordinateRecord logic = view.viewCoordinateRecord().logicCoordinate();
        long concept = KernelConcept.ACTIVE_STATE.nid();

        Region stated = draw(viewProperties, definitionOf(concept, logic.statedAxiomsPatternNid()), "stated");
        assertSame(KLDiTreeControl.class, stated.getClass(), "the stated definition is edited in the EL++ editor");
        KLDiTreeControl editor = (KLDiTreeControl) stated;
        assertInstanceOf(KLDiTreeControlSkin.class, onFx(editor::getSkin));
        assertEquals(concept, (long) onFx(editor::getRootConceptNid), "rooted at the concept it defines");
        assertNotNull(onFx(editor::getComponentSlotFactory), "with a search control to pick concepts with");
        assertNotNull(onFx(editor::getValue));
        assertFalse(onFx(editor::getTitle).isBlank(), "and titled by its field");

        Region inferred = draw(viewProperties, definitionOf(concept, logic.inferredAxiomsPatternNid()), "inferred");
        assertSame(KLReadOnlyDiTreeControl.class, inferred.getClass(),
                "no editor claims the inferred definition: it is shown read-only");

        for (String name : List.of("stated", "inferred")) {
            assertTrue(Files.size(DRAWN.resolve(name + ".png")) > 0, name + " was drawn");
            assertTrue(Files.readString(DRAWN.resolve(name + ".txt")).lines().count() > 3, name + " has rows");
        }
    }
}
