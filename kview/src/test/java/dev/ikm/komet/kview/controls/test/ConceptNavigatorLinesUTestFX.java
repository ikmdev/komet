package dev.ikm.komet.kview.controls.test;

import dev.ikm.komet.kview.controls.ConceptNavigatorTreeItem;
import dev.ikm.komet.kview.controls.KLConceptNavigatorControl;
import dev.ikm.komet.navigator.graph.Navigator;
import dev.ikm.tinkar.common.id.Nid;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.EntityProxy;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TreeCell;
import javafx.scene.layout.StackPane;
import org.eclipse.collections.api.factory.Lists;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.api.FxService;
import org.testfx.api.FxToolkit;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The connecting lines of the concept navigator stay with the rows when the tree reuses its cells.
 * <pre>
 *   Health concept
 *   ├─ Finding 0 … Finding 3
 *   └─ Qualifier value
 *      └─ Value 0 … Value 29
 * </pre>
 */
@ExtendWith(ApplicationExtension.class)
class ConceptNavigatorLinesUTestFX {

    private static final Map<Long, String> NAMES = new HashMap<>();
    private static final Set<Long> NON_LEAVES = new HashSet<>();

    /** Not final: TestFX sets this field by reflection, and the JDK warns on stderr when a final field is set that way. */
    private FxRobot robot = new FxRobot();
    private KLConceptNavigatorControl control;
    private ConceptNavigatorTreeItem rootItem;
    private ConceptNavigatorTreeItem qualifierItem;

    @BeforeAll
    static void startEphemeralStore() throws Exception {
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("concept-navigator-lines-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    @BeforeEach
    void setup() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            Navigator navigator = navigator();
            rootItem = item(navigator, "Health concept", true);
            for (int i = 0; i < 4; i++) {
                rootItem.getChildren().add(item(navigator, "Finding " + i, false));
            }
            qualifierItem = item(navigator, "Qualifier value", true);
            for (int i = 0; i < 30; i++) {
                qualifierItem.getChildren().add(item(navigator, "Value " + i, false));
            }
            rootItem.getChildren().add(qualifierItem);
            rootItem.setExpanded(true);
            qualifierItem.setExpanded(true);

            control = new KLConceptNavigatorControl();
            control.setNavigator(navigator);
            control.setShowRoot(true);
            control.setRoot(rootItem);

            StackPane column = new StackPane(control);
            column.setStyle("-fx-background-color: #E7EBF1;");
            Scene scene = new Scene(column, 448, 500);
            scene.getStylesheets().add(KLConceptNavigatorControl.class
                    .getResource("/dev/ikm/komet/kview/mvvm/view/kview.css").toExternalForm());
            stage.setScene(scene);
            stage.show();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @AfterEach
    void cleanup() throws Exception {
        FxToolkit.cleanupStages();
    }

    @Test
    void rowsKeepTheirLinesAfterABranchIsClosedAndOpenedAgain() {
        Map<String, Long> before = lineCounts();
        assertEquals(0L, before.get("Finding 0"), "no line into the rows below the root");
        assertEquals(1L, before.get("Value 0"), "one curved line into the row");

        robot.interact(() -> qualifierItem.setExpanded(false));
        WaitForAsyncUtils.waitForFxEvents();
        robot.interact(() -> qualifierItem.setExpanded(true));
        WaitForAsyncUtils.waitForFxEvents();
        capture("reopened");

        assertEquals(before, lineCounts());
    }

    @Test
    void rowsKeepTheirLinesAfterTheWholeTreeIsClosedAndOpenedAgain() {
        Map<String, Long> before = lineCounts();

        robot.interact(() -> rootItem.setExpanded(false));
        WaitForAsyncUtils.waitForFxEvents();
        robot.interact(() -> rootItem.setExpanded(true));
        WaitForAsyncUtils.waitForFxEvents();

        assertEquals(before, lineCounts());
    }

    @Test
    void rowsKeepTheirLinesAfterScrollingAwayAndBack() {
        Map<String, Long> before = lineCounts();

        for (int round = 0; round < 3; round++) {
            robot.interact(() -> control.scrollTo(control.getExpandedItemCount() - 1));
            WaitForAsyncUtils.waitForFxEvents();
            lineCounts().forEach((name, count) -> assertEquals(name.startsWith("Value") ? 1L : 0L, count, name));
            robot.interact(() -> control.scrollTo(0));
            WaitForAsyncUtils.waitForFxEvents();
        }

        assertEquals(before, lineCounts());
    }

    /** The number of curved connecting lines, dashed, in each visible row, by the name of its concept. */
    private Map<String, Long> lineCounts() {
        Map<String, Long> counts = new TreeMap<>();
        for (Node cell : robot.lookup(".navigator-tree-cell").queryAll()) {
            if (cell.isVisible() && cell.getParent().isVisible() && !((TreeCell<?>) cell).isEmpty()
                    && cell.lookup(".concept-label") instanceof Label label) {
                counts.put(label.getText(), ((Parent) cell).getChildrenUnmodifiable().stream()
                        .filter(child -> child.getStyleClass().contains("dashed-curved-line"))
                        .count());
            }
        }
        return counts;
    }

    private void capture(String name) {
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(control).getImage(),
                Path.of("target", "concept-navigator-lines-" + name + ".png"));
    }

    private static ConceptNavigatorTreeItem item(Navigator navigator, String name, boolean hasChildren) {
        ConceptFacade concept = EntityProxy.Concept.make(name, UUID.randomUUID());
        NAMES.put(concept.nid(), name);
        if (hasChildren) {
            NON_LEAVES.add(concept.nid());
        }
        return new ConceptNavigatorTreeItem(navigator, concept, -1);
    }

    /** A navigator that names the concepts; the test builds the tree itself. */
    private Navigator navigator() {
        ViewCalculator viewCalculator = (ViewCalculator) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{ViewCalculator.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getDescriptionTextOrNid" -> NAMES.get(Nid.nidOf(args[0]));
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> "ViewCalculator for the lines test";
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        return (Navigator) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{Navigator.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "isLeaf" -> !NON_LEAVES.contains((Long) args[0]);
                    case "getChildEdges", "getParentEdges" -> Lists.immutable.empty();
                    case "getChildNids", "getParentNids", "getRootNids" -> new long[0];
                    case "isChildOf", "isDescendentOf" -> false;
                    case "getViewCalculator" -> viewCalculator;
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> "Navigator for the lines test";
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }
}
