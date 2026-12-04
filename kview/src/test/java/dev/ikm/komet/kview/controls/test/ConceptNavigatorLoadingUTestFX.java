package dev.ikm.komet.kview.controls.test;

import dev.ikm.komet.kview.controls.ConceptNavigatorTreeItem;
import dev.ikm.komet.kview.controls.KLConceptNavigatorControl;
import dev.ikm.komet.kview.controls.skin.ConceptNavigatorHelper;
import dev.ikm.komet.navigator.graph.Navigator;
import dev.ikm.tinkar.common.id.Nid;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.coordinate.navigation.calculator.Edge;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.EntityProxy;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;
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
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the concept navigator shows while a concept loads its children: a spinner in place of the
 * row's arrow, and, while the row is open, a row below it that says how many concepts are coming.
 * <pre>
 *   Concept model attribute
 *   └─ Concept model object attribute
 *      ├─ Access
 *      ├─ Component          open, loads its children
 *      ├─ Direct site
 *      └─ Property
 * </pre>
 */
@ExtendWith(ApplicationExtension.class)
class ConceptNavigatorLoadingUTestFX {

    private static final Map<Long, String> NAMES = new HashMap<>();
    private static final Set<Long> NON_LEAVES = new HashSet<>();
    /** The children the navigator reports for "Component". */
    private static final int EDGE_COUNT = 3;

    /** Not final: TestFX sets this field by reflection, and the JDK warns on stderr when a final field is set that way. */
    private FxRobot robot = new FxRobot();
    private KLConceptNavigatorControl control;
    private ConceptNavigatorTreeItem componentItem;
    private long componentNid;
    /** Holds the navigator's answer about the children of "Component" back until it is opened. */
    private CountDownLatch buildGate;

    @BeforeAll
    static void startEphemeralStore() throws Exception {
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("concept-navigator-loading-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    @BeforeEach
    void setup() throws Exception {
        buildGate = new CountDownLatch(0);
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            ConceptFacade root = concept("Concept model attribute", true);
            ConceptFacade object = concept("Concept model object attribute", true);
            ConceptFacade access = concept("Access", false);
            ConceptFacade component = concept("Component", true);
            ConceptFacade directSite = concept("Direct site", false);
            ConceptFacade property = concept("Property", false);
            componentNid = component.nid();
            Navigator navigator = navigator();

            control = new KLConceptNavigatorControl();
            control.setHeader("Concept Header");
            control.setNavigator(navigator);
            ConceptNavigatorTreeItem rootItem = new ConceptNavigatorTreeItem(navigator, root, -1);
            ConceptNavigatorTreeItem objectItem = new ConceptNavigatorTreeItem(navigator, object, root.nid());
            componentItem = new ConceptNavigatorTreeItem(navigator, component, object.nid());
            objectItem.getChildren().add(new ConceptNavigatorTreeItem(navigator, access, object.nid()));
            objectItem.getChildren().add(componentItem);
            objectItem.getChildren().add(new ConceptNavigatorTreeItem(navigator, directSite, object.nid()));
            objectItem.getChildren().add(new ConceptNavigatorTreeItem(navigator, property, object.nid()));
            rootItem.getChildren().add(objectItem);
            rootItem.setExpanded(true);
            objectItem.setExpanded(true);
            componentItem.setExpanded(true);
            control.setShowRoot(true);
            control.setRoot(rootItem);

            // On the navigator's light column, as in the app.
            StackPane column = new StackPane(control);
            column.setStyle("-fx-background-color: #E7EBF1;");
            Scene scene = new Scene(column, 448, 260);
            scene.getStylesheets().add(KLConceptNavigatorControl.class
                    .getResource("/dev/ikm/komet/kview/mvvm/view/kview.css").toExternalForm());
            stage.setScene(scene);
            stage.show();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @AfterEach
    void cleanup() throws Exception {
        buildGate.countDown();
        FxToolkit.cleanupStages();
    }

    @Test
    void anOpenConceptThatLoadsItsChildrenShowsASpinnerAndARowWithTheirCount() {
        robot.interact(() -> {
            componentItem.setLoading(true);
            componentItem.setLoadingChildCount(40_123);
        });
        WaitForAsyncUtils.waitForFxEvents();
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(control).getImage(),
                Path.of("target", "concept-navigator-loading.png"));

        Node cell = cellOf("Component");
        assertTrue(cell.lookup(".spinner").isVisible(), "the spinner");
        assertFalse(cell.lookup(".icon.disclosure").isVisible(), "the arrow it replaces");

        Node loadingRow = cell.lookup(".loading-row");
        assertNotNull(loadingRow, "the row that says the children are loading");
        assertEquals("Loading " + NumberFormat.getIntegerInstance().format(40_123) + " concepts…", textOf(loadingRow));
        Bounds tile = inScene(cell.lookup(".concept-tile"));
        Bounds row = inScene(loadingRow);
        Bounds next = inScene(cellOf("Direct site").lookup(".concept-tile"));
        assertTrue(row.getMinY() >= tile.getMaxY(), "below the tile of its concept");
        assertTrue(next.getMinY() >= row.getMaxY(), "above the next concept");
        assertTrue(row.getMinX() > tile.getMinX(), "one level in, where the children will appear");
        assertEquals(tile.getMaxX(), row.getMaxX(), 0.5, "as far right as the tiles");
        assertEquals(tile.getHeight(), row.getHeight(), 0.5, "as tall as a tile");
    }

    @Test
    void theRowSaysThatConceptsAreComingBeforeTheirCountIsKnown() {
        robot.interact(() -> componentItem.setLoading(true));
        WaitForAsyncUtils.waitForFxEvents();

        Node cell = cellOf("Component");
        assertTrue(cell.lookup(".spinner").isVisible(), "the spinner");
        assertEquals("Loading concepts…", textOf(cell.lookup(".loading-row")));
    }

    @Test
    void aClosedConceptThatLoadsItsChildrenShowsOnlyTheSpinner() {
        robot.interact(() -> {
            componentItem.setExpanded(false);
            componentItem.setLoading(true);
            componentItem.setLoadingChildCount(40_123);
        });
        WaitForAsyncUtils.waitForFxEvents();

        Node cell = cellOf("Component");
        assertTrue(cell.lookup(".spinner").isVisible(), "the spinner");
        assertNull(cell.lookup(".loading-row"), "no row for children that would not show");
    }

    @Test
    void theIndicatorGoesWhenTheChildrenHaveArrived() {
        robot.interact(() -> {
            componentItem.setLoading(true);
            componentItem.setLoadingChildCount(40_123);
        });
        WaitForAsyncUtils.waitForFxEvents();
        robot.interact(() -> {
            componentItem.setLoading(false);
            componentItem.setLoadingChildCount(0);
        });
        WaitForAsyncUtils.waitForFxEvents();

        Node cell = cellOf("Component");
        assertFalse(cell.lookup(".spinner").isVisible(), "the spinner");
        assertTrue(cell.lookup(".icon.disclosure").isVisible(), "the arrow, back");
        assertNull(cell.lookup(".loading-row"), "the row that said the children were loading");
        assertEquals(inScene(cellOf("Access")).getHeight(), inScene(cell).getHeight(), 0.5, "the row, as tall as the others again");
    }

    @Test
    void childrenThatTakeLongAreAnnouncedAfterAShortWaitAndUntilTheyArrive() throws Exception {
        buildGate = new CountDownLatch(1);
        AtomicLong announcedAt = new AtomicLong();
        List<Integer> counts = new ArrayList<>();
        robot.interact(() -> {
            componentItem.loadingProperty().subscribe(loading -> {
                if (loading) {
                    announcedAt.compareAndSet(0, System.nanoTime());
                }
            });
            componentItem.loadingChildCountProperty().subscribe(count -> counts.add(count.intValue()));
        });

        long startedAt = System.nanoTime();
        Future<Boolean> children = ConceptNavigatorHelper.fetchChildrenTask(control, componentItem);
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> announcedAt.get() != 0);
        WaitForAsyncUtils.waitForFxEvents();

        // The navigator has not answered yet: the row is there all the same, without a count.
        assertTrue(announcedAt.get() - startedAt >= TimeUnit.MILLISECONDS.toNanos(250), "not before the short wait");
        assertEquals("Loading concepts…", textOf(cellOf("Component").lookup(".loading-row")));

        buildGate.countDown();
        children.get(5, TimeUnit.SECONDS);
        WaitForAsyncUtils.waitForFxEvents();

        assertEquals(List.of(0, EDGE_COUNT, 0), counts, "the count, from the moment the navigator answered until the children arrived");
        assertFalse(componentItem.isLoading());
        assertNull(cellOf("Component").lookup(".loading-row"));
    }

    @Test
    void childrenThatArriveAtOnceAreNotAnnounced() throws Exception {
        List<Boolean> announced = new ArrayList<>();
        robot.interact(() -> componentItem.loadingProperty().subscribe(loading -> {
            if (loading) {
                announced.add(true);
            }
        }));

        ConceptNavigatorHelper.fetchChildrenTask(control, componentItem).get(5, TimeUnit.SECONDS);
        // Longer than the wait before the children would be announced.
        robot.sleep(600);
        WaitForAsyncUtils.waitForFxEvents();

        assertEquals(List.of(), announced);
        assertFalse(componentItem.isLoading());
    }

    private Node cellOf(String name) {
        return robot.lookup(".navigator-tree-cell").queryAll().stream()
                .filter(cell -> cell.lookup(".concept-label") instanceof Label label && name.equals(label.getText()))
                .findFirst().orElseThrow();
    }

    private static String textOf(Node loadingRow) {
        return ((TextFlow) loadingRow.lookup(".loading-text")).getChildren().stream()
                .map(part -> ((Text) part).getText())
                .collect(Collectors.joining());
    }

    private static Bounds inScene(Node node) {
        return node.localToScene(node.getBoundsInLocal());
    }

    private static ConceptFacade concept(String name, boolean hasChildren) {
        ConceptFacade concept = EntityProxy.Concept.make(name, UUID.randomUUID());
        NAMES.put(concept.nid(), name);
        if (hasChildren) {
            NON_LEAVES.add(concept.nid());
        }
        return concept;
    }

    /**
     * A navigator that names the concepts and reports {@value #EDGE_COUNT} children for "Component". The test
     * builds the tree itself; the navigator is asked for those children only by the control's own fetch, and
     * {@link #buildGate} holds its answer back.
     */
    private Navigator navigator() {
        ViewCalculator viewCalculator = (ViewCalculator) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{ViewCalculator.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getDescriptionTextOrNid" -> NAMES.get(Nid.nidOf(args[0]));
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> "ViewCalculator for the loading test";
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        ImmutableList<Edge> componentEdges = Lists.immutable.withAll(java.util.stream.IntStream.range(0, EDGE_COUNT)
                .mapToObj(index -> edgeTo(concept("child " + index, false).nid()))
                .toList());
        return (Navigator) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{Navigator.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "isLeaf" -> !NON_LEAVES.contains((Long) args[0]);
                    case "getChildEdges" -> {
                        if ((Long) args[0] != componentNid) {
                            yield Lists.immutable.empty();
                        }
                        buildGate.await();
                        yield componentEdges;
                    }
                    case "getParentEdges" -> Lists.immutable.empty();
                    case "getChildNids", "getParentNids", "getRootNids" -> new long[0];
                    case "isChildOf", "isDescendentOf" -> false;
                    case "getViewCalculator" -> viewCalculator;
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> "Navigator for the loading test";
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private Edge edgeTo(long nid) {
        return (Edge) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Edge.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "destinationNid" -> nid;
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> "Edge to " + nid;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }
}
