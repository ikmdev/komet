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
package dev.ikm.komet.kview.klauthoring.editable.ditreefield.test;

import dev.ikm.komet.framework.observable.ObservableEntityHandle;
import dev.ikm.komet.framework.observable.ObservableField;
import dev.ikm.komet.framework.view.ObservableViewNoOverride;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.controls.KLDiTreeControl;
import dev.ikm.komet.kview.klfields.KlFieldHelper;
import dev.ikm.komet.kview.mvvm.view.genpurpose.StatedDefinitionSeeds;
import dev.ikm.tinkar.common.id.PublicId;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.DataActivity;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.common.util.broadcast.Subscriber;
import dev.ikm.tinkar.coordinate.Coordinates;
import dev.ikm.tinkar.coordinate.stamp.calculator.Latest;
import dev.ikm.tinkar.coordinate.stamp.calculator.StampCalculator;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.EntityService;
import dev.ikm.tinkar.entity.FieldRecord;
import dev.ikm.tinkar.entity.SemanticEntityVersion;
import dev.ikm.tinkar.entity.SemanticRecord;
import dev.ikm.tinkar.entity.StampRecord;
import dev.ikm.tinkar.entity.graph.DiTreeEntity;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.entity.transaction.StampedWriter;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.EntityProxy;
import dev.ikm.tinkar.terms.KernelConcept;
import dev.ikm.tinkar.terms.KernelPattern;
import dev.ikm.tinkar.terms.State;
import javafx.application.Platform;
import javafx.scene.layout.Region;
import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.factory.Sets;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.lang.ref.Reference;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The stated definition's field shows what the store holds after a change that reaches the store
 * from a thread other than the FX thread: an edit that is discarded, or a version that arrives
 * already published.
 *
 * <p>The store tells its subscribers of a change one after another, on the thread that made the
 * change. The field is one subscriber: it asks the FX thread to read the definition again. Each
 * stamp calculator is another: it forgets the latest version it had kept for the changed
 * component. A calculator made after the field, as one is when the view of an open window changes,
 * is told after the field. While the writer's thread is still on its way to that calculator, the
 * FX thread is free to refresh the field, and a field that asked the calculator for the version it
 * had kept was given the version from before the change. Nothing told the field again, so it went
 * on showing a discarded edit. The Unpublished Changes tray publishes and discards on a pool
 * thread, and the Assistant and a pull write on threads of their own.
 *
 * <p>The field now reads the definition past what a calculator has kept. Each test makes the field
 * as a window makes it, through {@link KlFieldHelper}, on the reasoned IKE starter set in a store
 * made for the test, under the headless toolkit. {@link WhileTheFxThreadRuns} holds the writer's
 * thread, between the field and the calculators made after it, until the FX thread has done what it
 * was asked: the order in which a busy writer and an idle FX thread run, made the same in every run.
 */
class KlStatedAxiomDiTreeFieldRefreshTest {

    private static final File STARTER_DATA = new File("target/data", "ike-starter-set-reasoned-pb.zip");

    private static final String NECESSARY = "a necessary set";
    private static final String SUFFICIENT = "a sufficient set";

    private static boolean fxReady;

    @BeforeAll
    static void start() throws Exception {
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("stated-definition-field-refresh-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        assertTrue(STARTER_DATA.exists(), "Starter data must be at " + STARTER_DATA.getAbsolutePath());
        assertTrue(new LoadEntitiesFromProtobufFile(STARTER_DATA).compute().getTotalCount() > 0);
        selectHeadlessFx();
        try {
            CountDownLatch latch = new CountDownLatch(1);
            Platform.startup(latch::countDown);
            fxReady = latch.await(10, TimeUnit.SECONDS);
        } catch (IllegalStateException alreadyStarted) {
            fxReady = true;
        } catch (Throwable cannotStart) {
            fxReady = false;
        }
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    @Test
    @DisplayName("An edit discarded from another thread is no longer shown")
    void anEditDiscardedFromAnotherThreadIsNoLongerShown() throws Exception {
        assumeTrue(fxReady, "JavaFX toolkit unavailable");
        try (ShownDefinition shown = ShownDefinition.open("Discarded edit probe")) {

            shown.discardAnEditFromAnotherThread();

            shown.assertShows(NECESSARY, "the definition as it was before the discarded edit");
            assertEquals(1, shown.versionCount(), "the field wrote nothing of its own");
        }
    }

    @Test
    @DisplayName("An edit discarded from another thread is no longer shown under a view changed since the window opened")
    void anEditDiscardedFromAnotherThreadIsNoLongerShownUnderAChangedView() throws Exception {
        assumeTrue(fxReady, "JavaFX toolkit unavailable");
        try (ShownDefinition shown = ShownDefinition.open("Discarded edit under a changed view probe")) {
            shown.changeTheView();

            shown.discardAnEditFromAnotherThread();

            shown.assertShows(NECESSARY, "the definition as it was before the discarded edit");
            assertEquals(1, shown.versionCount(), "the field wrote nothing of its own");
        }
    }

    @Test
    @DisplayName("A version that arrives from another thread is shown under a view changed since the window opened")
    void aVersionThatArrivesFromAnotherThreadIsShownUnderAChangedView() throws Exception {
        assumeTrue(fxReady, "JavaFX toolkit unavailable");
        try (ShownDefinition shown = ShownDefinition.open("Arriving version under a changed view probe")) {
            shown.changeTheView();
            // An edit published from the FX thread, as an edit in another window of the journal is.
            onFx(() -> {
                try (StampedWriter writer = openWriter("an edit published in another window")) {
                    shown.write(writer, StatedDefinitionSeeds.seedDefinition(false));
                    writer.commit();
                }
                return null;
            });
            shown.assertShows(SUFFICIENT, "the edit published in another window");
            long published = shown.latest().get().stamp().time();

            // A later version that arrives with its stamp already committed, as a pull or a load writes it.
            offFx(() -> {
                StampRecord stamp = StampRecord.make(UUID.randomUUID(), State.ACTIVE, published + 1,
                        KernelConcept.USER.publicId(), KernelConcept.PRIMORDIAL_MODULE.publicId(),
                        KernelConcept.DEVELOPMENT_PATH.publicId());
                EntityService.get().putEntity(stamp, DataActivity.LOADING_CHANGE_SET);
                SemanticRecord arriving = SemanticRecord.build(shown.definitionUuid,
                        KernelPattern.EL_PLUS_PLUS_STATED_AXIOMS_PATTERN.nid(), shown.conceptNid,
                        stamp.lastVersion(), Lists.immutable.<Object>of(StatedDefinitionSeeds.seedDefinition(true)));
                EntityService.get().putEntity(arriving, DataActivity.LOADING_CHANGE_SET);
            });

            shown.assertShows(NECESSARY, "the version that arrived");
            assertEquals(3, shown.versionCount(), "the field wrote nothing of its own");
        }
    }

    /**
     * A new concept's stated definition, shown by the field a window makes for it. The definition
     * starts as one necessary set, published.
     */
    private static final class ShownDefinition implements AutoCloseable {

        final ViewProperties viewProperties;
        final PublicId conceptId;
        final long conceptNid;
        final UUID definitionUuid;
        final long definitionNid;
        /** A module of no version here: excluding it from the view changes the view and nothing it shows. */
        final ConceptFacade unrelatedModule;
        final KLDiTreeControl control;
        final WhileTheFxThreadRuns whileTheFxThreadRuns;
        /**
         * The calculator of the changed view, held as the rest of a window holds the one it draws
         * with. A view's calculators are kept only while something holds them, and a calculator made
         * anew has kept nothing.
         */
        private ViewCalculator changedViewCalculator;

        private ShownDefinition(String name) throws Exception {
            this.viewProperties = new ObservableViewNoOverride(Coordinates.View.DefaultView(), name + " journal view")
                    .makeOverridableViewProperties(name);
            this.conceptId = PublicIds.newRandom();
            this.definitionUuid = UUID.randomUUID();
            PublicId moduleId = PublicIds.newRandom();
            try (StampedWriter writer = openWriter(name)) {
                this.conceptNid = writer.concept(conceptId);
                writer.fullyQualifiedName(conceptId, name);
                this.definitionNid = write(writer, StatedDefinitionSeeds.seedDefinition(true));
                this.unrelatedModule = EntityProxy.Concept.make(writer.concept(moduleId));
                writer.fullyQualifiedName(moduleId, name + ", an unrelated module");
                writer.commit();
            }
            this.control = onFx(() -> {
                ObservableField<?> field = ObservableEntityHandle
                        .getSemanticSnapshotOrThrow(definitionNid, viewProperties.calculator())
                        .getLatestFields().get().get(0);
                Region made = KlFieldHelper.createReadOnlyKlField((FieldRecord<?>) field.field(), field,
                        viewProperties, null, UUID.randomUUID());
                return assertInstanceOf(KLDiTreeControl.class, made, "the stated definition is edited in the EL++ editor");
            });
            // After the field, and before any calculator made from here on.
            this.whileTheFxThreadRuns = new WhileTheFxThreadRuns(definitionNid);
            Entity.provider().addSubscriberWithWeakReference(whileTheFxThreadRuns);
            assertShows(NECESSARY, "the definition as it was published");
        }

        static ShownDefinition open(String name) throws Exception {
            return new ShownDefinition(name);
        }

        /** Writes a version of the definition under the writer's stamp. */
        long write(StampedWriter writer, DiTreeEntity definition) {
            return writer.semantic(PublicIds.of(definitionUuid),
                    KernelPattern.EL_PLUS_PLUS_STATED_AXIOMS_PATTERN.publicId(), conceptId, definition);
        }

        /**
         * Excludes the unrelated module from the window's view, as its coordinates menu does. The view
         * shows the same versions, and reads them from here on with a stamp calculator made now:
         * after the field.
         */
        void changeTheView() throws Exception {
            StampCalculator before = viewProperties.nodeView().calculator().stampCalculator();
            onFx(() -> {
                viewProperties.nodeView().stampCoordinate().excludedModuleSpecificationsProperty()
                        .setValue(Sets.immutable.of(unrelatedModule));
                return null;
            });
            changedViewCalculator = viewProperties.nodeView().calculator();
            assertNotSame(before, changedViewCalculator.stampCalculator(),
                    "the changed view reads with a stamp calculator of its own");
            assertShows(NECESSARY, "the definition, which the changed view sees as before");
        }

        /**
         * Another window of the journal saves an edit of the definition without publishing it, on
         * the FX thread, and the edit is then discarded on another thread, as the Unpublished
         * Changes tray discards.
         */
        void discardAnEditFromAnotherThread() throws Exception {
            StampedWriter pending = onFx(() -> {
                StampedWriter writer = openWriter("an edit not published yet");
                write(writer, StatedDefinitionSeeds.seedDefinition(false));
                return writer;
            });
            assertShows(SUFFICIENT, "the edit, while it is pending");

            offFx(pending::cancel);
        }

        /** The latest version of the definition in the store, read past what a calculator has kept. */
        Latest<SemanticEntityVersion> latest() {
            return viewProperties.nodeView().calculator().latestNoCache(definitionNid);
        }

        /** How many versions of the definition the store reads. */
        int versionCount() {
            return EntityHandle.get(definitionNid).expectEntity().versions().size();
        }

        /**
         * The field shows the definition the store holds, and that definition is the one expected.
         * Whatever the FX thread was asked to do before this is done first.
         */
        void assertShows(String expected, String what) throws Exception {
            assertNull(whileTheFxThreadRuns.failure.get(), "the writer's thread waited for the FX thread in vain");
            DiTreeEntity shownTree = onFx(control::getValue);
            DiTreeEntity stored = (DiTreeEntity) latest().get().fieldValues().get(0);
            assertEquals(expected, kind(stored), "the store holds " + what);
            assertEquals(expected, kind(shownTree), "the field shows " + what);
            assertEquals(stored, shownTree, "the field shows the definition the store holds");
        }

        @Override
        public void close() {
            Entity.provider().removeSubscriber(whileTheFxThreadRuns);
            Reference.reachabilityFence(changedViewCalculator);
        }
    }

    /**
     * A subscriber of the store that, told of a change to one component on a thread other than the FX
     * thread, waits until the FX thread has done what it was asked so far. It stands where the
     * subscribers of a running Komet stand between a field and the calculators made after it: while
     * the writer's thread works through them, the FX thread refreshes the field.
     */
    private static final class WhileTheFxThreadRuns implements Subscriber<Long> {

        private final long nid;
        /** Set when the FX thread did not answer; the store only logs what a subscriber throws. */
        final AtomicReference<String> failure = new AtomicReference<>();

        WhileTheFxThreadRuns(long nid) {
            this.nid = nid;
        }

        @Override
        public void onNext(Long changedNid) {
            if (changedNid != nid || Platform.isFxApplicationThread()) {
                return;
            }
            CountDownLatch done = new CountDownLatch(1);
            Platform.runLater(done::countDown);
            try {
                if (!done.await(10, TimeUnit.SECONDS)) {
                    failure.set("The FX thread did not run within 10 s of a change");
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                failure.set("Interrupted while waiting for the FX thread");
            }
        }
    }

    /** What a definition's tree holds: one necessary set, or one sufficient set. */
    private static String kind(DiTreeEntity definition) {
        boolean necessary = definition.containsVertexWithMeaning(KernelConcept.NECESSARY_SET);
        boolean sufficient = definition.containsVertexWithMeaning(KernelConcept.SUFFICIENT_SET);
        if (necessary == sufficient) {
            return necessary ? "both sets" : "neither set";
        }
        return necessary ? NECESSARY : SUFFICIENT;
    }

    /** A writer whose stamp stays uncommitted until it commits, and is canceled if it does not. */
    private static StampedWriter openWriter(String name) {
        return StampedWriter.open(name, State.ACTIVE, KernelConcept.USER, KernelConcept.PRIMORDIAL_MODULE,
                KernelConcept.DEVELOPMENT_PATH);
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

    /** Runs work on the FX thread, after whatever that thread was asked before, and waits for it. */
    private static <T> T onFx(Callable<T> work) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(work.call());
            } catch (Throwable failure) {
                result.completeExceptionally(failure);
            }
        });
        return result.get(30, TimeUnit.SECONDS);
    }

    /** Runs work on a thread of its own, which is not the FX thread, and waits for it. */
    private static void offFx(Runnable work) throws Exception {
        CompletableFuture<Void> result = new CompletableFuture<>();
        Thread thread = new Thread(() -> {
            try {
                work.run();
                result.complete(null);
            } catch (Throwable failure) {
                result.completeExceptionally(failure);
            }
        }, "another writer");
        thread.setDaemon(true);
        thread.start();
        result.get(30, TimeUnit.SECONDS);
    }
}
