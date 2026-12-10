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

import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.entity.boundary.ModuleResidence;
import dev.ikm.tinkar.entity.graph.DiTreeEntity;
import dev.ikm.tinkar.entity.graph.adaptor.axiom.LogicalAxiom;
import dev.ikm.tinkar.entity.graph.adaptor.axiom.LogicalExpressionBuilder;
import dev.ikm.tinkar.entity.transaction.StampedWriter;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.EntityProxy;
import dev.ikm.tinkar.terms.KernelConcept;
import dev.ikm.tinkar.terms.KernelPattern;
import dev.ikm.tinkar.terms.State;

/**
 * The modules the tray's tests write changes in: a module of its own for a document, as a document
 * writes one, so a change's reach is read the way it is in use, from the parent its module states.
 */
final class TrayTestModules {

    private TrayTestModules() {
    }

    /**
     * Writes a document's own module under itself and publishes it: its concept, its name and the
     * parent it states.
     *
     * @param name   the module's name, which is the document's
     * @param parent what the module is a kind of: {@code KernelConcept.SHARED_MODULE} for a shared
     *               document, {@code FILE_MODULE} for one opened from a file, {@code LOCAL_MODULE}
     *               for one kept only in the knowledge base
     * @return the module
     */
    static ConceptFacade write(String name, ConceptFacade parent) {
        ConceptFacade module = EntityProxy.Concept.make(name, PublicIds.newRandom());
        ModuleResidence.writeModule(module, parent, () -> {
            try (StampedWriter writer = StampedWriter.open(name, State.ACTIVE, KernelConcept.USER, module,
                    KernelConcept.DEVELOPMENT_PATH)) {
                writer.concept(module.publicId());
                writer.fullyQualifiedName(module.publicId(), name);
                LogicalExpressionBuilder axioms = new LogicalExpressionBuilder();
                axioms.NecessarySet(axioms.And(new LogicalAxiom.Atom[] {axioms.ConceptAxiom(parent)}));
                writer.semantic(PublicIds.newRandom(), KernelPattern.EL_PLUS_PLUS_STATED_AXIOMS_PATTERN.publicId(),
                        module.publicId(), (DiTreeEntity) axioms.build().sourceGraph());
                writer.commit();
            }
        });
        return module;
    }
}
