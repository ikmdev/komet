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

import dev.ikm.komet.kview.mvvm.view.changes.PublishStamps;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.entity.ConceptRecord;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.EntityVersion;
import dev.ikm.tinkar.entity.StampEntity;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.entity.transaction.Transaction;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.KernelConcept;
import dev.ikm.tinkar.terms.State;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Publishing keeps the module a version is written in. Two concepts are written in two modules, as
 * a journal's window and a document each write theirs, and are published together on a path neither
 * is on: each comes out in its own module, where before both came out in the one module chosen in
 * the tray's footer.
 */
class PublishStampsTest {

    private static final File STARTER_DATA = new File("target/data/ike-starter-set-reasoned-pb.zip");

    private static final ConceptFacade ONE_MODULE = KernelConcept.SOLOR_OVERLAY_MODULE;
    private static final ConceptFacade ANOTHER_MODULE = KernelConcept.PRIMORDIAL_MODULE;
    private static final ConceptFacade WRITTEN_ON = KernelConcept.DEVELOPMENT_PATH;
    private static final ConceptFacade PUBLISHED_ON = KernelConcept.MASTER_PATH;

    @BeforeAll
    static void loadStarterSet() throws Exception {
        assertTrue(STARTER_DATA.exists(), "Starter data must be at " + STARTER_DATA.getAbsolutePath());
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("publish-stamps-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        assertTrue(new LoadEntitiesFromProtobufFile(STARTER_DATA).compute().getTotalCount() > 0);
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    /** A new concept with one uncommitted version, written in a module on the path windows write on. */
    private static long newConcept(Transaction transaction, ConceptFacade module) {
        StampEntity<?> stamp = transaction.getStamp(State.ACTIVE, KernelConcept.USER.nid(), module.nid(), WRITTEN_ON.nid());
        ConceptRecord concept = ConceptRecord.build(UUID.randomUUID(), stamp.lastVersion());
        transaction.addComponent(concept);
        Entity.provider().putEntity(concept);
        return concept.nid();
    }

    private static EntityVersion onlyVersion(long nid) {
        Entity<?> entity = EntityHandle.get(nid).expectEntity();
        assertEquals(1, entity.versions().size(), "moving a version to a path replaces it and adds none");
        return entity.versions().getFirst();
    }

    @Test
    @DisplayName("Versions written in two modules are published on the chosen path, each in its own module")
    void publishingKeepsEachVersionsModule() {
        Transaction transaction = new Transaction("publishing keeps each version's module");
        long one = newConcept(transaction, ONE_MODULE);
        long another = newConcept(transaction, ANOTHER_MODULE);

        PublishStamps.moveToPath(one, PUBLISHED_ON.nid());
        PublishStamps.moveToPath(another, PUBLISHED_ON.nid());

        for (long nid : new long[]{one, another}) {
            assertTrue(onlyVersion(nid).uncommitted(), "moved, and not yet published");
            assertEquals(PUBLISHED_ON.nid(), onlyVersion(nid).stamp().pathNid());
        }
        assertEquals(ONE_MODULE.nid(), onlyVersion(one).stamp().moduleNid());
        assertEquals(ANOTHER_MODULE.nid(), onlyVersion(another).stamp().moduleNid());

        transaction.commit();

        for (long nid : new long[]{one, another}) {
            assertFalse(onlyVersion(nid).uncommitted(), "published");
            assertEquals(PUBLISHED_ON.nid(), onlyVersion(nid).stamp().pathNid());
        }
        assertEquals(ONE_MODULE.nid(), onlyVersion(one).stamp().moduleNid());
        assertEquals(ANOTHER_MODULE.nid(), onlyVersion(another).stamp().moduleNid());
    }

    @Test
    @DisplayName("A version already on the chosen path keeps the stamp it has")
    void aVersionOnThePathIsLeftAsItIs() {
        Transaction transaction = new Transaction("a version on the path is left as it is");
        long concept = newConcept(transaction, ONE_MODULE);
        long stamp = onlyVersion(concept).stampNid();

        PublishStamps.moveToPath(concept, WRITTEN_ON.nid());
        assertEquals(stamp, onlyVersion(concept).stampNid());

        PublishStamps.moveToPath(concept, PUBLISHED_ON.nid());
        assertNotEquals(stamp, onlyVersion(concept).stampNid());
        transaction.cancel();
    }
}
