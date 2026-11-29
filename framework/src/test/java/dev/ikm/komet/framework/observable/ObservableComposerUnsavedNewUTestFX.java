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
package dev.ikm.komet.framework.observable;

import dev.ikm.komet.framework.testing.JavaFXThreadExtension;
import dev.ikm.komet.framework.testing.JavaFXThreadExtension.RunOnJavaFXThread;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.coordinate.Calculators;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.fixtures.StarterDataEphemeralProvider;
import dev.ikm.tinkar.terms.KernelConcept;
import dev.ikm.tinkar.terms.KernelPattern;
import dev.ikm.tinkar.terms.State;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A new component's builder wraps its record in an observable before the record is written, and
 * {@link ObservableComposer#commit()} refuses while the store holds no version of one: committing
 * then would lose it without a word. The refusal leaves the transaction open, so the component
 * can be saved, or discarded, and the commit made again.
 */
@ExtendWith({JavaFXThreadExtension.class, StarterDataEphemeralProvider.class})
@RunOnJavaFXThread
class ObservableComposerUnsavedNewUTestFX {

    private static ObservableComposer newComposer(String comment) {
        return ObservableComposer.create(Calculators.View.Default(), State.ACTIVE, KernelConcept.USER,
                KernelConcept.PRIMORDIAL_MODULE, KernelConcept.DEVELOPMENT_PATH, comment);
    }

    /** A committed concept to hang description semantics on. */
    private static ObservableConcept newCommittedConcept() {
        ObservableComposer composer = newComposer("concept");
        ObservableComposer.EntityComposer<ObservableConceptVersion.Editable, ObservableConcept> conceptComposer =
                composer.composeConcept(PublicIds.newRandom());
        conceptComposer.save();
        composer.commit();
        return conceptComposer.getEntity();
    }

    /** A new description of the concept, its text set and its composer not saved. */
    private static ObservableComposer.EntityComposer<ObservableSemanticVersion.Editable, ObservableSemantic> unsavedDescription(
            ObservableComposer composer, ObservableConcept concept, String text) {
        ObservableComposer.EntityComposer<ObservableSemanticVersion.Editable, ObservableSemantic> semanticComposer =
                composer.composeSemantic(PublicIds.newRandom(), concept, KernelPattern.DESCRIPTION_PATTERN);
        var fields = semanticComposer.getEditableVersion().getEditableFields();
        for (var field : fields) {
            if (field.getValue() instanceof String) {
                field.setObjectValue(text);
                return semanticComposer;
            }
        }
        throw new IllegalStateException("The description pattern has no string field");
    }

    private static Entity<?> stored(long nid) {
        return EntityHandle.get(nid).orNull();
    }

    @Test
    @DisplayName("A new concept whose composer was never saved refuses the commit, which goes through once it is saved")
    void commitRefusesANewConceptItsComposerNeverSaved() {
        ObservableComposer composer = newComposer("unsaved concept");
        var conceptComposer = composer.composeConcept(PublicIds.newRandom());
        ObservableConcept concept = conceptComposer.getEntity();

        IllegalStateException refusal = assertThrows(IllegalStateException.class, composer::commit);

        assertTrue(refusal.getMessage().contains("concept " + concept.publicId().idString()),
                "the refusal names the unsaved concept: " + refusal.getMessage());
        assertEquals(ObservableComposer.TransactionState.UNCOMMITTED, composer.getTransactionState(),
                "the transaction stays open");
        assertNull(stored(concept.nid()), "nothing of the concept was written");

        conceptComposer.save();
        composer.commit();

        assertEquals(ObservableComposer.TransactionState.COMMITTED, composer.getTransactionState());
        assertTrue(stored(concept.nid()).committed(), "the saved concept was committed");
    }

    @Test
    @DisplayName("A new semantic with a value set is written by the commit's own save of its edit, so the commit goes through")
    void aNewSemanticWithAValueIsWrittenByTheCommit() {
        ObservableConcept concept = newCommittedConcept();
        ObservableComposer composer = newComposer("semantic saved by the commit");
        ObservableSemantic description = unsavedDescription(composer, concept, "written at commit").getEntity();

        composer.commit();

        assertTrue(stored(description.nid()).committed(), "the commit saved and committed the new semantic");
    }

    @Test
    @DisplayName("Discarding a never-saved new concept lets the commit publish the rest of the transaction")
    void discardingANeverSavedNewConceptLetsTheRestCommit() {
        ObservableConcept concept = newCommittedConcept();
        ObservableComposer composer = newComposer("discard the unsaved concept");
        ObservableSemantic description = unsavedDescription(composer, concept, "kept").getEntity();
        ObservableConcept unsaved = composer.composeConcept(PublicIds.newRandom()).getEntity();
        assertThrows(IllegalStateException.class, composer::commit);

        composer.discardUnsavedEdits(unsaved.nid());
        composer.commit();

        assertTrue(stored(description.nid()).committed(), "the description saved before the refusal was committed");
        assertNull(stored(unsaved.nid()), "the discarded concept was never written");
    }

    @Test
    @DisplayName("Withdrawing a never-saved new concept discards it rather than failing on its absence")
    void withdrawingANeverSavedNewConceptDiscardsIt() {
        ObservableComposer composer = newComposer("withdraw the unsaved concept");
        ObservableConcept unsaved = composer.composeConcept(PublicIds.newRandom()).getEntity();

        assertFalse(composer.withdraw(unsaved.nid()), "nothing was saved to withdraw");
        assertFalse(composer.hasUncommittedChanges(), "nothing of the concept is left to commit");
        composer.commit();
        assertNull(stored(unsaved.nid()));
    }
}
