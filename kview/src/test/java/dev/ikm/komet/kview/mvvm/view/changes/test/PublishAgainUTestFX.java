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
package dev.ikm.komet.kview.mvvm.view.changes.test;

import dev.ikm.komet.framework.view.ObservableViewNoOverride;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.controls.CommitCheck;
import dev.ikm.komet.kview.controls.Toast;
import dev.ikm.komet.kview.controls.UnsentChanges;
import dev.ikm.komet.kview.klwindows.AbstractEntityChapterKlWindow;
import dev.ikm.komet.kview.mvvm.view.genpurpose.GenPurposeWindowView;
import dev.ikm.komet.kview.mvvm.view.journal.JournalController;
import dev.ikm.komet.layout.editor.StandardEditorWindows;
import dev.ikm.komet.preferences.KometPreferences;
import dev.ikm.komet.preferences.KometPreferencesImpl;
import dev.ikm.tinkar.common.alert.AlertCategory;
import dev.ikm.tinkar.common.alert.AlertObject;
import dev.ikm.tinkar.common.alert.AlertStreams;
import dev.ikm.tinkar.common.alert.AlertType;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.common.util.broadcast.CommitBroadcaster;
import dev.ikm.tinkar.common.util.broadcast.Subscriber;
import dev.ikm.tinkar.coordinate.Coordinates;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.entity.transaction.StampedWriter;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.EntityFacade;
import dev.ikm.tinkar.terms.EntityProxy;
import dev.ikm.tinkar.terms.KernelConcept;
import dev.ikm.tinkar.terms.State;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxToolkit;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The standard Concept window offers Publish for changes that did not reach the IKE Service, and sends
 * the same ones again. The plugin's part is played here: it says which stamps are unsent and what came
 * of sending them.
 */
@ExtendWith(ApplicationExtension.class)
class PublishAgainUTestFX {

    private static final File STARTER_DATA = new File("target/data/ike-starter-set-reasoned-pb.zip");
    private static KometPreferences preferences;

    private final List<AbstractEntityChapterKlWindow> windows = new ArrayList<>();
    private final Set<Long> unsent = new TreeSet<>();
    private final List<Set<Long>> requests = new ArrayList<>();
    /** What the journal's toast said. */
    private final List<String> shown = new ArrayList<>();
    private int commits;
    private boolean serviceIsAway;

    private final Consumer<CommitBroadcaster.CommitNotification> onCommit = commit -> {
        commits++;
        if (serviceIsAway) {
            for (long stampNid : commit.stampNids()) {
                unsent.add(stampNid);
            }
        }
        answer();
    };
    private final Subscriber<AlertObject> onRequest = request -> {
        if (!request.getAlertDescription().isEmpty()) {
            Set<Long> stamps = Set.of(request.getAlertDescription().split(",")).stream()
                    .map(Long::valueOf).collect(Collectors.toSet());
            requests.add(stamps);
            if (!serviceIsAway) {
                unsent.removeAll(stamps);
            }
            answer();
        }
    };

    private void answer() {
        tellUnsent();
        AlertStreams.get(CommitCheck.STREAM).dispatch(new AlertObject("outcome", "",
                serviceIsAway ? AlertType.WARNING : AlertType.SUCCESS, AlertCategory.COMMIT));
    }

    private void tellUnsent() {
        AlertStreams.get(UnsentChanges.STREAM).dispatch(new AlertObject("unsent",
                unsent.stream().map(String::valueOf).collect(Collectors.joining(",")),
                AlertType.INFORMATION, AlertCategory.COMMIT));
    }

    @BeforeAll
    static void loadStarterSet() throws Exception {
        assertTrue(STARTER_DATA.exists(), "Starter data must be at " + STARTER_DATA.getAbsolutePath());
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT, Files.createTempDirectory("publish-again-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        assertTrue(new LoadEntitiesFromProtobufFile(STARTER_DATA).compute().getTotalCount() > 0);
        preferences = KometPreferencesImpl.getConfigurationRootPreferences().node("test-publish-again");
        FxToolkit.registerPrimaryStage();
        onFx(() -> {
            StandardEditorWindows.ensureStandardWindows(preferences.node("standard-windows"), journalView().calculator());
            return null;
        });
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    /** A journal with nothing but the toast that the window says "Changes published" in. */
    private static JournalController journalWithAToast(Toast toast) throws Exception {
        JournalController journal = new JournalController();
        Field field = JournalController.class.getDeclaredField("toast");
        field.setAccessible(true);
        field.set(journal, toast);
        return journal;
    }

    @SuppressWarnings("unchecked")
    private static List<JournalController> openJournals() throws Exception {
        Field field = JournalController.class.getDeclaredField("OPEN_JOURNALS");
        field.setAccessible(true);
        return (List<JournalController>) field.get(null);
    }

    @BeforeEach
    void connect() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(stage -> {
            StackPane root = new StackPane();
            stage.setScene(new Scene(root, 600, 400));
            stage.show();
            try {
                openJournals().add(journalWithAToast(new Toast(root) {
                    @Override
                    public void show(Status status, String message) {
                        shown.add(message);
                    }
                }));
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        CommitBroadcaster.subscribe(onCommit);
        AlertStreams.get(UnsentChanges.REQUESTS).addSubscriberWithWeakReference(onRequest);
        tellUnsent();
    }

    @AfterEach
    void disconnect() throws Exception {
        onFx(() -> {
            windows.forEach(AbstractEntityChapterKlWindow::releaseSubscriptions);
            openJournals().clear();
            return null;
        });
        CommitBroadcaster.unsubscribe(onCommit);
        AlertStreams.get(UnsentChanges.REQUESTS).removeSubscriber(onRequest);
        unsent.clear();
        tellUnsent();
    }

    private static ViewProperties journalView() {
        return new ObservableViewNoOverride(Coordinates.View.DefaultView(), "journal view")
                .makeOverridableViewProperties("journal");
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        T result = FxToolkit.setupFixture(work);
        WaitForAsyncUtils.waitForFxEvents();
        return result;
    }

    private static StampedWriter writer(String name) {
        return StampedWriter.open(name, State.ACTIVE, KernelConcept.USER, KernelConcept.SOLOR_OVERLAY_MODULE,
                KernelConcept.DEVELOPMENT_PATH);
    }

    private static ConceptFacade writeConcept(String name, StampedWriter writer) {
        ConceptFacade concept = EntityProxy.Concept.make(name, PublicIds.of(UUID.randomUUID()));
        writer.concept(concept.publicId());
        writer.fullyQualifiedName(concept.publicId(), name);
        return concept;
    }

    private static ConceptFacade commitConcept(String name) {
        try (StampedWriter writer = writer(name)) {
            ConceptFacade concept = writeConcept(name, writer);
            writer.commit();
            return concept;
        }
    }

    private GenPurposeWindowView open(ConceptFacade concept) throws Exception {
        return onFx(() -> {
            // By name, because kview does not export the window's package to this module.
            AbstractEntityChapterKlWindow window = (AbstractEntityChapterKlWindow) Class
                    .forName("dev.ikm.komet.kview.klwindows.genpurpose.GenPurposeKLWindow")
                    .getConstructor(UUID.class, EntityFacade.class, ViewProperties.class, KometPreferences.class, KometPreferences.class)
                    .newInstance(UUID.randomUUID(), concept, journalView(), null,
                            preferences.node("standard-windows").node(StandardEditorWindows.CONCEPT_WINDOW));
            windows.add(window);
            return (GenPurposeWindowView) window.fxObject();
        });
    }

    private static void press(GenPurposeWindowView window) throws Exception {
        onFx(() -> {
            window.getOnPublish().run();
            return null;
        });
    }

    private static int versions(ConceptFacade concept) {
        return EntityHandle.get(concept.nid()).expectEntity().versions().size();
    }

    @Test
    void publishStaysOn_andSendsTheSameVersionsAgain_untilTheyArrive() throws Exception {
        serviceIsAway = true;
        ConceptFacade concept = commitConcept("Lung");
        Set<Long> failed = Set.copyOf(unsent);
        int versions = versions(concept);
        GenPurposeWindowView window = open(concept);    // as one closed and opened again
        assertFalse(window.isPublishDisable());
        assertTrue(window.isUnpublishedHintVisible());
        assertFalse(window.isUnpublishedDiscardVisible(), "what is committed cannot be discarded");

        press(window);
        assertFalse(window.isPublishDisable(), "failed again");
        assertEquals(List.of(), shown, "the warning says it");
        assertTrue(window.isUnpublishedHintVisible());

        serviceIsAway = false;
        press(window);
        assertEquals(List.of(failed, failed), requests);
        assertFalse(window.isUnpublishedHintVisible());
        assertEquals(List.of("Changes published"), shown);
        assertEquals(1, commits, "nothing new was committed");
        assertEquals(versions, versions(concept));
    }

    @Test
    void everyWindowOnTheConceptFollows() throws Exception {
        ConceptFacade concept = commitConcept("Heart");
        GenPurposeWindowView one = open(concept);
        GenPurposeWindowView two = open(concept);
        assertFalse(one.isUnpublishedHintVisible());

        serviceIsAway = true;
        try (StampedWriter writer = writer("Edit")) {
            writer.concept(concept.publicId());
            writer.commit();
        }
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(one.isUnpublishedHintVisible());
        assertTrue(two.isUnpublishedHintVisible());

        serviceIsAway = false;
        press(one);
        assertFalse(one.isUnpublishedHintVisible());
        assertFalse(two.isUnpublishedHintVisible());
    }

    @Test
    void discardIsOfferedOnlyForWhatIsNotCommitted() throws Exception {
        serviceIsAway = true;
        ConceptFacade concept = commitConcept("Liver");
        try (StampedWriter open = writer("Open")) {
            open.fullyQualifiedName(concept.publicId(), "Liver, another name");
            GenPurposeWindowView window = open(concept);
            assertTrue(window.isUnpublishedDiscardVisible());
        }
        assertFalse(open(concept).isUnpublishedDiscardVisible());
    }

    @Test
    void withNothingUnsent_asOnALocalKnowledgeBase_nothingIsSentAgain() throws Exception {
        ConceptFacade concept = commitConcept("Kidney");
        GenPurposeWindowView window = open(concept);
        assertFalse(window.isUnpublishedHintVisible());
        press(window);
        assertEquals(List.of(), requests);
        assertEquals(1, commits);
    }
}
