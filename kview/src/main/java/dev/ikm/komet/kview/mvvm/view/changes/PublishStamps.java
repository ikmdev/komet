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
package dev.ikm.komet.kview.mvvm.view.changes;

import dev.ikm.tinkar.entity.ConceptVersionRecord;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.EntityVersion;
import dev.ikm.tinkar.entity.PatternVersionRecord;
import dev.ikm.tinkar.entity.SemanticVersionRecord;
import dev.ikm.tinkar.entity.StampEntity;
import dev.ikm.tinkar.entity.transaction.Transaction;

/**
 * The STAMP a version saved in an open transaction is published under: the module it is written in,
 * on the path chosen at publish. The unpublished-changes tray lists each change under that module,
 * and the module under its reach ({@link UnpublishedSection}).
 * <p>
 * A version's module says where its data is kept and how far it reaches: a document's own module is
 * local or shared, and a module of the knowledge base's own content is in every copy of the knowledge
 * base ({@link dev.ikm.tinkar.entity.boundary.ModuleResidence}). Whatever wrote the version chose the
 * module, so publishing keeps it. The unpublished-changes tray once moved every version it published
 * to the one module chosen in its footer, the journal's own by default. A concept a document had
 * written in its own module was then published in the journal's module, which widened its reach
 * without the person asking for that.
 */
public final class PublishStamps {

    private PublishStamps() {
    }

    /**
     * Moves every uncommitted version of a component onto a path, where it is on another, and leaves
     * each in the module it is written in: the version is rewritten under a new uncommitted stamp of
     * its own transaction, and the store gives up the version under the old stamp in the same write
     * ({@link dev.ikm.tinkar.entity.EntityService#putEntityReplacingVersion}). A version in no open
     * transaction is left as it is.
     *
     * @param nid     the component's nid
     * @param pathNid the nid of the path to publish on
     */
    public static void moveToPath(long nid, long pathNid) {
        Entity<?> entity = EntityHandle.get(nid).orNull();
        if (entity == null) {
            return;
        }
        for (EntityVersion version : entity.versions()) {
            if (!version.uncommitted()) {
                continue;
            }
            StampEntity<?> stamp = version.stamp();
            if (stamp.pathNid() == pathNid) {
                continue;
            }
            Transaction transaction = Transaction.forVersion(version).orElse(null);
            if (transaction == null) {
                // Not in an open transaction: not the tray's to move.
                continue;
            }
            StampEntity<?> newStamp = transaction.getStamp(version.state(), stamp.authorNid(), stamp.moduleNid(), pathNid);
            Entity<?> analogue = switch (version) {
                case ConceptVersionRecord concept ->
                        concept.chronology().without(concept).with(concept.withStampNid(newStamp.nid())).build();
                case SemanticVersionRecord semantic ->
                        semantic.chronology().without(semantic).with(semantic.withStampNid(newStamp.nid())).build();
                case PatternVersionRecord pattern ->
                        pattern.chronology().without(pattern).with(pattern.withStampNid(newStamp.nid())).build();
                default -> throw new IllegalStateException("Not a concept, semantic or pattern version: " + version);
            };
            Entity.provider().putEntityReplacingVersion(analogue, stamp.nid());
        }
    }
}
