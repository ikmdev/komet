package dev.ikm.komet.kview.controls.test;

import dev.ikm.komet.kview.controls.ConceptNavigatorTreeItem;
import dev.ikm.komet.kview.controls.KLConceptNavigatorControl;
import dev.ikm.komet.navigator.graph.Navigator;
import dev.ikm.tinkar.common.id.Nid;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.coordinate.navigation.calculator.Edge;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.EntityService;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.KernelConcept;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TreeItem;
import javafx.scene.layout.StackPane;
import org.eclipse.collections.api.factory.Lists;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.api.FxToolkit;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;

import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the concept navigator does when it is told that anything may have changed, as it is when a
 * server that was away is back: what could not be read then is read again. The concepts are in a real
 * store; the navigator answers from {@link #CHILDREN}, and as a server that is away while told so.
 */
@ExtendWith(ApplicationExtension.class)
class ConceptNavigatorRecheckUTestFX {

    private static final Map<Long, String> NAMES = new ConcurrentHashMap<>();
    private static final Map<Long, List<Long>> CHILDREN = new ConcurrentHashMap<>();
    /** The concepts whose children cannot be read. */
    private static final Set<Long> UNREADABLE = ConcurrentHashMap.newKeySet();
    /** The concepts that cannot be read, so they are left out of their parent's children. */
    private static final Set<Long> MISSING = ConcurrentHashMap.newKeySet();

    /** Not final: TestFX sets this field by reflection, and the JDK warns on stderr when a final field is set that way. */
    private FxRobot robot = new FxRobot();
    private KLConceptNavigatorControl control;
    /** Holds back the answer whether {@link #slowNid} has children. */
    private volatile CountDownLatch slow = new CountDownLatch(0);
    private volatile long slowNid = Nid.NONE;
    // Concepts of the store, standing for: a root, Phenomenon, Medical device, its child, and a sibling
    private final long root = KernelConcept.ROOT_VERTEX.nid();
    private final long phenomenon = KernelConcept.LANGUAGE.nid();
    private final long device = KernelConcept.USER.nid();
    private final long pump = KernelConcept.MASTER_PATH.nid();
    private final long object = KernelConcept.ENGLISH_LANGUAGE.nid();

    @BeforeAll
    static void startStore() throws Exception {
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("concept-navigator-recheck-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        File starterData = new File("target/data", "ike-starter-set-reasoned-pb.zip");
        assertTrue(new LoadEntitiesFromProtobufFile(starterData).compute().getTotalCount() > 0);
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    @BeforeEach
    void setup() throws Exception {
        NAMES.putAll(Map.of(root, "Root", phenomenon, "Phenomenon", device, "Medical device", pump, "Pump", object, "Object"));
        CHILDREN.putAll(Map.of(root, List.of(phenomenon), phenomenon, List.of(device, object), device, List.of(pump)));
        UNREADABLE.clear();
        MISSING.clear();
    }

    @AfterEach
    void cleanup() throws Exception {
        slow.countDown();
        FxToolkit.cleanupStages();
    }

    private void show() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            control = new KLConceptNavigatorControl();
            control.setNavigator(navigator());
            Scene scene = new Scene(new StackPane(control), 448, 400);
            scene.getStylesheets().add(KLConceptNavigatorControl.class
                    .getResource("/dev/ikm/komet/kview/mvvm/view/kview.css").toExternalForm());
            stage.setScene(scene);
            stage.show();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static void serverIsBack() {
        UNREADABLE.clear();
        MISSING.clear();
        EntityService.get().dispatch((long) Nid.NONE);
    }

    private void open(long nid) throws Exception {
        robot.interact(() -> item(nid).setExpanded(true));
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> !item(nid).getChildren().isEmpty());
        WaitForAsyncUtils.waitForFxEvents();
    }

    @Test
    void aConceptShownWithoutChildrenGetsItsArrowAndOpens() throws Exception {
        UNREADABLE.add(device);
        show();
        open(phenomenon);
        assertTrue(item(device).isLeaf());
        assertTrue(cellOf("Medical device").lookup(".icon.leaf") != null, "no arrow");
        robot.interact(() -> control.getSelectionModel().select(item(object)));

        serverIsBack();
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> !item(device).isLeaf());
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> cellOf("Medical device").lookup(".icon.disclosure") != null);

        assertTrue(item(phenomenon).isExpanded(), "what was open stays open");
        assertEquals(object, control.getSelectionModel().getSelectedItem().getValue().nid(), "and what was selected, selected");
        assertTrue(item(object).isLeaf(), "a concept that has no children still has none");
        open(device);
        assertEquals(List.of(pump), childrenOf(device));
    }

    @Test
    void aConceptOpenedWhileItWasTakenForALeafOpensToo() throws Exception {
        UNREADABLE.add(device);
        show();
        open(phenomenon);
        robot.interact(() -> item(device).setExpanded(true));

        serverIsBack();
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> !item(device).isLeaf());
        open(device);
        assertEquals(List.of(pump), childrenOf(device));
    }

    @Test
    void childrenThatWereLeftOutAreAddedInTheirPlace() throws Exception {
        MISSING.add(device);
        show();
        open(phenomenon);
        assertEquals(List.of(object), childrenOf(phenomenon));
        robot.interact(() -> control.getSelectionModel().select(item(object)));

        serverIsBack();
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> childrenOf(phenomenon).size() == 2);
        WaitForAsyncUtils.waitForFxEvents();

        assertEquals(List.of(device, object), childrenOf(phenomenon));
        assertTrue(item(phenomenon).isExpanded());
        assertEquals(object, control.getSelectionModel().getSelectedItem().getValue().nid());
    }

    @Test
    void aRowDoesNotMakeTheWindowWaitForTheServer() throws Exception {
        show();
        slow = new CountDownLatch(1);
        slowNid = object;
        robot.interact(() -> item(phenomenon).setExpanded(true));

        // The children are there but for one answer: the concept says that it is loading, and the window is free.
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> cellOf("Phenomenon").lookup(".loading-row") != null);
        assertTrue(item(phenomenon).getChildren().isEmpty());

        // A row that is drawn without an answer, one far down a long list say, takes its mark when it comes.
        slowNid = phenomenon;
        TreeItem<ConceptFacade> pending = new ConceptNavigatorTreeItem(control.getNavigator(), item(phenomenon).getValue(), root);
        assertFalse(WaitForAsyncUtils.asyncFx(pending::isLeaf).get(2, TimeUnit.SECONDS));

        slow.countDown();
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> item(phenomenon).getChildren().size() == 2);
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(item(object).isLeaf());
        assertTrue(cellOf("Object").lookup(".icon.leaf") != null);
    }

    private List<Long> childrenOf(long nid) {
        return item(nid).getChildren().stream().map(child -> child.getValue().nid()).toList();
    }

    private TreeItem<ConceptFacade> item(long nid) {
        return find(control.getRoot(), nid);
    }

    private static TreeItem<ConceptFacade> find(TreeItem<ConceptFacade> from, long nid) {
        if (from.getValue().nid() == nid) {
            return from;
        }
        for (TreeItem<ConceptFacade> child : List.copyOf(from.getChildren())) {
            TreeItem<ConceptFacade> found = find(child, nid);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private Node cellOf(String name) {
        return robot.lookup(".navigator-tree-cell").queryAll().stream()
                .filter(cell -> cell.lookup(".concept-label") instanceof Label label && name.equals(label.getText()))
                .findFirst().orElseThrow();
    }

    private static List<Long> readable(long nid) {
        return UNREADABLE.contains(nid) ? List.of()
                : CHILDREN.getOrDefault(nid, List.of()).stream().filter(child -> !MISSING.contains(child)).toList();
    }

    private Navigator navigator() {
        ViewCalculator viewCalculator = (ViewCalculator) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{ViewCalculator.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getDescriptionTextOrNid" -> NAMES.get(Nid.nidOf(args[0]));
                    case "isDefined" -> false;
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> "ViewCalculator for the recheck test";
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        return (Navigator) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{Navigator.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "isLeaf" -> {
                        if ((Long) args[0] == slowNid) {
                            slow.await();
                        }
                        yield readable((Long) args[0]).isEmpty();
                    }
                    case "getChildEdges" -> Lists.immutable.withAll(readable((Long) args[0])).collect(this::edgeTo);
                    case "getParentEdges" -> Lists.immutable.empty();
                    case "getRootNids" -> new long[]{root};
                    case "getChildNids", "getParentNids" -> new long[0];
                    case "isChildOf", "isDescendentOf" -> false;
                    case "getViewCalculator" -> viewCalculator;
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> "Navigator for the recheck test";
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
