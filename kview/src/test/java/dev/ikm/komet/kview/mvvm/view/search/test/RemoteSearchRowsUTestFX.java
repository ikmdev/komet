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
package dev.ikm.komet.kview.mvvm.view.search.test;

import dev.ikm.komet.framework.Identicon;
import dev.ikm.komet.framework.view.ObservableViewNoOverride;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.events.MakeConceptWindowEvent;
import dev.ikm.komet.kview.events.MakeKLWindowEvent;
import dev.ikm.komet.kview.events.pattern.MakePatternWindowEvent;
import dev.ikm.komet.kview.mvvm.model.DragAndDropInfo;
import dev.ikm.komet.kview.mvvm.model.DragAndDropType;
import dev.ikm.komet.kview.mvvm.view.search.RemoteEntities;
import dev.ikm.komet.kview.mvvm.view.search.RemoteSemanticResult;
import dev.ikm.komet.kview.mvvm.view.search.SortResultConceptEntryController;
import dev.ikm.komet.kview.mvvm.view.search.SortResultSemanticEntryController;
import dev.ikm.tinkar.common.id.PublicId;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.RemoteConceptSearchService.GroupedResult;
import dev.ikm.tinkar.common.service.RemoteConceptSearchService.MatchingSemantic;
import dev.ikm.tinkar.common.service.RemoteConceptSearchService.SortOption;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.coordinate.Coordinates;
import dev.ikm.tinkar.entity.EntityService;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.events.Evt;
import dev.ikm.tinkar.events.EvtBusFactory;
import dev.ikm.tinkar.events.Subscriber;
import dev.ikm.tinkar.terms.KernelConcept;
import dev.ikm.tinkar.terms.KernelPattern;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import org.carlfx.cognitive.loader.Config;
import org.carlfx.cognitive.loader.FXMLMvvmLoader;
import org.carlfx.cognitive.loader.JFXNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testfx.api.FxToolkit;
import org.testfx.util.WaitForAsyncUtils;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.CURRENT_JOURNAL_WINDOW_TOPIC;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.VIEW_PROPERTIES;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The rows of a search that a server answered open, drag and show their state as a local search's do.
 * The starter set stands for what this session holds, and a function for the server's load.
 */
class RemoteSearchRowsUTestFX {

    private static final File STARTER_DATA = new File("target/data/ike-starter-set-reasoned-pb.zip");

    private final UUID journal = UUID.randomUUID();
    private final List<Evt> events = new CopyOnWriteArrayList<>();
    private final List<Subscriber<?>> listeners = new CopyOnWriteArrayList<>();
    private final List<List<UUID>> loaded = new CopyOnWriteArrayList<>();
    private ViewProperties view;

    @BeforeAll
    static void startStoreAndToolkit() throws Exception {
        assertTrue(STARTER_DATA.exists(), "Starter data must be at " + STARTER_DATA.getAbsolutePath());
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("remote-search-rows-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        assertTrue(new LoadEntitiesFromProtobufFile(STARTER_DATA).compute().getTotalCount() > 0);
        FxToolkit.registerPrimaryStage();
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    @BeforeEach
    void listen() throws Exception {
        subscribe(MakeKLWindowEvent.class);
        subscribe(MakeConceptWindowEvent.class);
        subscribe(MakePatternWindowEvent.class);
        view = onFx(() -> new ObservableViewNoOverride(Coordinates.View.DefaultView(), "journal view")
                .makeOverridableViewProperties("journal"));
    }

    @AfterEach
    void cleanUp() throws Exception {
        EvtBusFactory.getDefaultEvtBus().unsubscribe(listeners.toArray(Subscriber[]::new));
        FxToolkit.cleanupStages();
    }

    private <T extends Evt> void subscribe(Class<T> type) {
        Subscriber<T> listener = events::add;
        listeners.add(listener);
        EvtBusFactory.getDefaultEvtBus().subscribe(journal, type, listener);
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        return FxToolkit.setupFixture(work);
    }

    private static List<UUID> uuids(PublicId id) {
        return List.of(id.asUuidArray());
    }

    private RemoteEntities server() {
        return new RemoteEntities(ids -> {
            loaded.add(ids);
            return PrimitiveData.nid(PublicIds.of(ids.toArray(UUID[]::new)));
        });
    }

    private <C> JFXNode<Pane, C> row(Class<C> controller, String fxml) throws Exception {
        return onFx(() -> {
            Config config = new Config(controller.getResource(fxml));
            config.updateViewModel("searchEntryViewModel", viewModel -> viewModel
                    .addProperty(VIEW_PROPERTIES, view)
                    .addProperty(CURRENT_JOURNAL_WINDOW_TOPIC, journal));
            return FXMLMvvmLoader.make(config);
        });
    }

    private JFXNode<Pane, SortResultSemanticEntryController> semanticRow() throws Exception {
        JFXNode<Pane, SortResultSemanticEntryController> row =
                row(SortResultSemanticEntryController.class, "search-result-semantic-entry.fxml");
        row.controller().setRemoteEntities(server());
        FxToolkit.setupStage(stage -> stage.setScene(new Scene(row.node(), 372, 60)));
        return row;
    }

    /** The result of a search that matched one of the component's names. */
    private static RemoteSemanticResult result(PublicId component, boolean componentActive) {
        PublicId name = EntityService.get().semanticsForComponentOfPattern(
                PrimitiveData.nid(component), KernelPattern.DESCRIPTION_PATTERN.nid()).toList().getFirst().publicId();
        return new RemoteSemanticResult(uuids(component), componentActive, uuids(name), "a <B>name</B>", 1);
    }

    private static void show(JFXNode<Pane, SortResultSemanticEntryController> row, RemoteSemanticResult result) throws Exception {
        onFx(() -> {
            row.controller().showRemote(result);
            return null;
        });
    }

    private static void doubleClick(Node node, boolean alt) throws Exception {
        onFx(() -> {
            node.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 5, 5, 5, 5, MouseButton.PRIMARY, 2,
                    false, false, alt, false, true, false, false, true, false, true, null));
            return null;
        });
    }

    private Evt awaitEvent() throws Exception {
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> !events.isEmpty());
        assertEquals(1, events.size());
        return events.getFirst();
    }

    private static DragAndDropInfo awaitDraggable(Node node) throws Exception {
        WaitForAsyncUtils.waitFor(5, TimeUnit.SECONDS, () -> node.getUserData() != null);
        assertNotNull(node.getOnDragDetected());
        return assertInstanceOf(DragAndDropInfo.class, node.getUserData());
    }

    @Test
    void aMatchedDescription_dragsItsConcept_andShowsItsOwnIdenticonAndState() throws Exception {
        var row = semanticRow();
        RemoteSemanticResult result = result(KernelConcept.ENGLISH_LANGUAGE.publicId(), false);
        show(row, result);

        DragAndDropInfo drag = awaitDraggable(row.node());
        assertEquals(DragAndDropType.CONCEPT, drag.type());
        assertTrue(PublicId.equals(KernelConcept.ENGLISH_LANGUAGE.publicId(), drag.publicId()));
        PublicId semantic = PublicIds.of(result.semanticIds().toArray(UUID[]::new));
        assertEquals(onFx(() -> Identicon.generateIdenticonImage(semantic)), onFx(() ->
                ((ImageView) row.node().lookup("#identicon")).getImage()), "the semantic's identicon");
        assertFalse(row.controller().isRetired(), "the description is active, whatever its concept is");
    }

    @Test
    void aMatchedDescription_opensItsConceptOrPattern_loadedFromTheServer() throws Exception {
        var row = semanticRow();
        show(row, result(KernelConcept.ENGLISH_LANGUAGE.publicId(), true));
        doubleClick(row.node(), false);
        MakeKLWindowEvent opened = assertInstanceOf(MakeKLWindowEvent.class, awaitEvent());
        assertEquals(KernelConcept.ENGLISH_LANGUAGE.nid(), opened.getEntityFacade().nid());
        assertEquals(List.of(uuids(KernelConcept.ENGLISH_LANGUAGE.publicId())), loaded);

        events.clear();
        show(row, result(KernelPattern.DESCRIPTION_PATTERN.publicId(), true));
        assertEquals(DragAndDropType.PATTERN, awaitDraggable(row.node()).type());
        doubleClick(row.node(), false);
        opened = assertInstanceOf(MakeKLWindowEvent.class, awaitEvent());
        assertEquals(KernelPattern.DESCRIPTION_PATTERN.nid(), opened.getEntityFacade().nid());
    }

    @Test
    void aReusedRow_keepsNothingOfTheResultItShowedBefore() throws Exception {
        var row = semanticRow();
        show(row, result(KernelConcept.ENGLISH_LANGUAGE.publicId(), true));
        awaitDraggable(row.node());

        RemoteSemanticResult unknown = new RemoteSemanticResult(List.of(UUID.randomUUID()), true, List.of(), "unknown", 1);
        onFx(() -> {
            row.controller().showRemote(unknown);
            assertNull(row.node().getUserData());
            assertNull(row.node().getOnDragDetected());
            return null;
        });
    }

    @Test
    void aPatternFoundByTheServer_opensAPatternWindow() throws Exception {
        var row = row(SortResultConceptEntryController.class, "search-result-concept-entry.fxml");
        FxToolkit.setupStage(stage -> stage.setScene(new Scene(row.node(), 372, 60)));
        onFx(() -> {
            row.controller().setRemoteEntities(server());
            row.controller().setData(null);
            row.controller().setRemotePublicIds(uuids(KernelPattern.DESCRIPTION_PATTERN.publicId()));
            return null;
        });

        doubleClick(row.node(), false);
        MakeKLWindowEvent opened = assertInstanceOf(MakeKLWindowEvent.class, awaitEvent());
        assertEquals(KernelPattern.DESCRIPTION_PATTERN.nid(), opened.getEntityFacade().nid());

        events.clear();
        doubleClick(row.node(), true);
        assertInstanceOf(MakePatternWindowEvent.class, awaitEvent());
        assertEquals(1, loaded.size(), "loaded once");
    }

    @Test
    void theServersResults_areListedByMatchedSemantic_byScoreOrByText() {
        String concept = UUID.randomUUID().toString();
        String retired = UUID.randomUUID().toString();
        String first = UUID.randomUUID().toString();
        List<GroupedResult> groups = List.of(
                new GroupedResult(List.of(concept), "Lung", "Lung", "", true, 3, List.of(
                        new MatchingSemantic(List.of(first), "<B>Lung</B> 10", "Lung 10", 3),
                        new MatchingSemantic(List.of(UUID.randomUUID().toString()), "<B>Lung</B> 9", "Lung 9", 1))),
                new GroupedResult(List.of(retired), "Old lung", "Old lung", "", false, 2, List.of(
                        new MatchingSemantic(List.of(UUID.randomUUID().toString()), "A <B>lung</B>", "A lung", 2))));

        List<RemoteSemanticResult> byScore = RemoteSemanticResult.of(groups, SortOption.SEMANTIC);
        assertEquals(List.of("<B>Lung</B> 10", "A <B>lung</B>", "<B>Lung</B> 9"),
                byScore.stream().map(RemoteSemanticResult::highlightedText).toList());
        assertEquals(List.of(UUID.fromString(first)), byScore.getFirst().semanticIds());
        assertEquals(List.of(UUID.fromString(concept)), byScore.getFirst().componentIds());
        assertFalse(byScore.get(1).componentActive());
        assertEquals(List.of("A <B>lung</B>", "<B>Lung</B> 9", "<B>Lung</B> 10"),
                RemoteSemanticResult.of(groups, SortOption.SEMANTIC_ALPHA).stream()
                        .map(RemoteSemanticResult::highlightedText).toList(), "9 before 10");
    }
}
