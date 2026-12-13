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

import dev.ikm.komet.terms.KometConcept;

import static dev.ikm.komet.terms.KometConcept.BLANK_CONCEPT;
import static dev.ikm.komet.terms.KometConcept.IMAGE_FIELD;
import static dev.ikm.tinkar.common.service.PrimitiveData.SCOPED_PATTERN_PUBLICID_FOR_NID;
import static dev.ikm.tinkar.terms.KernelConcept.*;

import dev.ikm.tinkar.common.id.LongIdCollection;
import dev.ikm.tinkar.common.id.LongIds;
import dev.ikm.tinkar.common.id.Nid;
import dev.ikm.tinkar.common.id.PublicId;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.component.SemanticVersion;
import dev.ikm.tinkar.coordinate.stamp.calculator.Latest;
import dev.ikm.tinkar.entity.EntityVersion;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.*;
import dev.ikm.tinkar.entity.graph.DiTreeEntity;
import dev.ikm.tinkar.entity.graph.adaptor.axiom.LogicalExpressionBuilder;
import dev.ikm.tinkar.entity.transaction.CancelVersionTask;
import dev.ikm.tinkar.entity.transaction.Transaction;
import dev.ikm.tinkar.terms.*;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.ObservableList;
import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.list.MutableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * JavaFX-native composer for building and managing observable entities with full UI binding support.
 * <p>ObservableComposer simplifies the creation and editing of Tinkar entities by providing a fluent,
 * type-safe API that integrates seamlessly with JavaFX properties and the Observable framework.
 * Unlike traditional composers that work with immutable entities, ObservableComposer leverages
 * {@link ObservableEntity}, {@link ObservableEntityVersion.Editable}, {@link ObservableField.Editable},
 * and {@link ObservableStamp} to provide real-time UI binding, change notifications, and
 * transaction management.
 *
 * <h2>Key Features for JavaFX Developers</h2>
 * <ul>
 *   <li><b>Direct UI Binding:</b> All entity properties are JavaFX observable, enabling
 *       bidirectional binding with UI controls</li>
 *   <li><b>Live Change Notifications:</b> UI automatically updates when entity data changes
 *       via JavaFX property listeners</li>
 *   <li><b>Transaction Management:</b> Integrated transaction lifecycle with observable state
 *       (pending, uncommitted, committed)</li>
 *   <li><b>Type-Safe API:</b> Fluent builders with compile-time type checking prevent
 *       runtime errors</li>
 *   <li><b>Observable Stamp Integration:</b> Uses {@link ObservableStamp} for automatic
 *       UI updates when stamps transition from uncommitted to committed</li>
 *   <li><b>Editable Version Support:</b> Works with {@link ObservableEntityVersion.Editable} for
 *       cached editing with save/commit/rollback capabilities</li>
 * </ul>
 *
 * <h2>Advantages Over Traditional Composer Approaches</h2>
 * <table style="border: 1px solid black; border-collapse: collapse;">
 * <caption>ObservableComposer vs Traditional Composer Comparison</caption>
 * <tr>
 *   <th>Feature</th>
 *   <th>Traditional Composer</th>
 *   <th>ObservableComposer</th>
 * </tr>
 * <tr>
 *   <td><b>UI Binding</b></td>
 *   <td>❌ Manual polling/refresh required</td>
 *   <td>✅ Automatic via JavaFX properties</td>
 * </tr>
 * <tr>
 *   <td><b>Change Notifications</b></td>
 *   <td>❌ No built-in notification</td>
 *   <td>✅ JavaFX property listeners + event bus</td>
 * </tr>
 * <tr>
 *   <td><b>Transaction State Visibility</b></td>
 *   <td>⚠️ Opaque, must track manually</td>
 *   <td>✅ Observable properties expose state</td>
 * </tr>
 * <tr>
 *   <td><b>Editing Experience</b></td>
 *   <td>⚠️ Immediate writes or manual buffering</td>
 *   <td>✅ {@link ObservableEntityVersion.Editable} with save/commit</td>
 * </tr>
 * <tr>
 *   <td><b>Stamp Lifecycle</b></td>
 *   <td>❌ Immutable stamps, no state tracking</td>
 *   <td>✅ {@link ObservableStamp} tracks uncommitted → committed</td>
 * </tr>
 * <tr>
 *   <td><b>Canonical Instance Guarantee</b></td>
 *   <td>❌ Multiple instances possible</td>
 *   <td>✅ Single observable per NID via cache</td>
 * </tr>
 * <tr>
 *   <td><b>Thread Safety Model</b></td>
 *   <td>✅ Thread-safe (immutable)</td>
 *   <td>⚠️ JavaFX thread only (enforced)</td>
 * </tr>
 * </table>
 *
 * <h2>Simplified Unified API</h2>
 * <p>ObservableComposer provides a simplified API through the {@link EntityComposer} interface that
 * eliminates the need to know whether you're creating or editing an entity. Simply provide a PublicId,
 * and the framework handles the rest:
 * <pre>{@code
 * ObservableComposer composer = ObservableComposer.builder()
 *     .author(KernelConcept.USER)
 *     .module(KernelConcept.PRIMORDIAL_MODULE)
 *     .path(KernelConcept.DEVELOPMENT_PATH)
 *     .build();
 *
 * // Simple unified API - just provide a PublicId
 * PublicId myConceptId = PublicIds.of(UUID.fromString("..."));
 * EntityComposer<ObservableConceptVersion.Editable, ObservableConcept> conceptComposer =
 *     composer.composeConcept(myConceptId);
 *
 * // The implementation (builder vs editor) is hidden - you just work with the entity
 * ObservableConceptVersion.Editable editable = conceptComposer.getEditableVersion();
 * ObservableConcept concept = conceptComposer.getEntity();
 * editable.editableStateProperty().set(State.ACTIVE);
 *
 * // Save and commit
 * conceptComposer.save();
 * composer.commit();
 * }</pre>
 * <p>The same pattern works for all entity types:
 * <ul>
 *   <li>{@link #composeConcept(PublicId)} - Compose concepts</li>
 *   <li>{@link #composeSemantic(PublicId, EntityFacade, PatternFacade)} - Compose semantics</li>
 *   <li>{@link #composePattern(PublicId)} - Compose patterns</li>
 * </ul>
 * <p><b>Key Benefits:</b>
 * <ul>
 *   <li>No need to know if entity exists - framework handles it automatically</li>
 *   <li>No builder vs editor classes to learn - just use {@link EntityComposer}</li>
 *   <li>Consistent API across all entity types</li>
 *   <li>Type-safe with full JavaFX property binding support</li>
 * </ul>
 *
 * <h2>Usage Patterns</h2>
 *
 * <p><b>Pattern 1: Creating New Entities with UI Binding</b>
 * <pre>{@code
 * // Create a new concept with observable properties
 * ObservableComposer composer = ObservableComposer.builder()
 *     .author(KernelConcept.USER)
 *     .module(KernelConcept.PRIMORDIAL_MODULE)
 *     .path(KernelConcept.DEVELOPMENT_PATH)
 *     .build();
 *
 * // Start building a concept
 * ObservableConceptBuilder conceptBuilder = composer.createConceptBuilder();
 *
 * // Get the editable version for UI binding
 * ObservableConceptVersion.Editable editableVersion = conceptBuilder.getEditableVersion();
 *
 * // Bind UI controls directly to editable properties
 * statusComboBox.valueProperty().bindBidirectional(
 *     editableVersion.editableStateProperty()
 * );
 *
 * // Save as uncommitted (visible in UI immediately)
 * conceptBuilder.save();
 *
 * // The UI will show uncommitted state via ObservableStamp
 * ObservableStamp stamp = editableVersion.getEditStamp();
 * uncommittedLabel.visibleProperty().bind(
 *     stamp.lastVersion().timeProperty().isEqualTo(Long.MAX_VALUE)
 * );
 *
 * // Commit the transaction (stamp transitions to committed)
 * composer.commit();
 * // UI automatically updates to show committed state
 * }</pre>
 *
 * <p><b>Pattern 2: Editing Existing Entities</b>
 * <pre>{@code
 * // Get an existing observable entity
 * ObservableConcept concept = ObservableEntityHandle.getConceptOrThrow(conceptNid);
 *
 * // Create composer with editing context
 * ObservableComposer composer = ObservableComposer.builder()
 *     .author(currentUser)
 *     .module(KernelConcept.PRIMORDIAL_MODULE)
 *     .path(KernelConcept.DEVELOPMENT_PATH)
 *     .build();
 *
 * // Edit the concept
 * ObservableConceptEditor editor = composer.editConcept(concept);
 *
 * // Get editable version
 * ObservableConceptVersion.Editable editable = editor.getEditableVersion();
 *
 * // UI controls bound to editable properties automatically show changes
 * stateField.textProperty().bind(editable.editableStateProperty().asString());
 *
 * // Check if dirty
 * saveButton.disableProperty().bind(editable.hasUnsavedChangesProperty().not());
 *
 * // Save and commit
 * editor.save();
 * composer.commit();
 * }</pre>
 *
 * <p><b>Pattern 3: Building Semantics with Fields</b>
 * <pre>{@code
 * ObservableComposer composer = ObservableComposer.builder()
 *     .author(KernelConcept.USER)
 *     .module(KernelConcept.PRIMORDIAL_MODULE)
 *     .path(KernelConcept.DEVELOPMENT_PATH)
 *     .build();
 *
 * // Create semantic on a concept
 * ObservableSemanticBuilder semanticBuilder = composer.createSemanticBuilder(
 *     referencedConcept,
 *     patternForDescription
 * );
 *
 * // Set field values
 * semanticBuilder
 *     .setFieldValue(0, "English description text")
 *     .setFieldValue(1, KernelConcept.ENGLISH_LANGUAGE)
 *     .setFieldValue(2, KernelConcept.FULLY_QUALIFIED_NAME_DESCRIPTION_TYPE);
 *
 * // Get editable fields for UI binding
 * ObservableList<ObservableField.Editable<?>> fields =
 *     semanticBuilder.getEditableFields();
 *
 * // Bind each field to UI
 * for (int i = 0; i < fields.size(); i++) {
 *     ObservableField.Editable<?> field = fields.get(i);
 *     TextField textField = textFields.get(i);
 *
 *     // Bidirectional binding
 *     if (field.getValue() instanceof String) {
 *         textField.textProperty().bindBidirectional(
 *             (javafx.beans.property.Property<String>) field.editableValueProperty()
 *         );
 *     }
 * }
 *
 * // Save and commit
 * semanticBuilder.save();
 * composer.commit();
 * }</pre>
 *
 * <p><b>Pattern 4: Transaction State Monitoring</b>
 * <pre>{@code
 * ObservableComposer composer = ObservableComposer.builder()
 *     .author(KernelConcept.USER)
 *     .module(KernelConcept.PRIMORDIAL_MODULE)
 *     .path(KernelConcept.DEVELOPMENT_PATH)
 *     .build();
 *
 * // Bind UI to transaction state
 * commitButton.disableProperty().bind(
 *     composer.hasUncommittedChangesProperty().not()
 * );
 *
 * rollbackButton.disableProperty().bind(
 *     composer.hasUncommittedChangesProperty().not()
 * );
 *
 * statusLabel.textProperty().bind(
 *     composer.transactionStateProperty().asString()
 * );
 *
 * // Create and modify entities...
 * var conceptComposer = composer.composeConcept(PublicIds.newRandom());
 * conceptComposer.getEditableVersion(); // hasUncommittedChangesProperty becomes true
 * conceptComposer.save();
 *
 * // User clicks commit button (automatically enabled)
 * composer.commit(); // hasUncommittedChangesProperty becomes false
 * }</pre>
 *
 * <h2>Thread Safety</h2>
 * <p><b>⚠️ IMPORTANT:</b> ObservableComposer must be used exclusively on the JavaFX application thread.
 * All methods enforce this requirement and will throw {@link RuntimeException} if called from
 * other threads. This is consistent with the Observable framework's threading model.
 *
 * <h2>Transaction Lifecycle</h2>
 * <p>ObservableComposer manages transactions automatically:
 * <ol>
 *   <li><b>Creation:</b> Transaction created lazily on first entity modification</li>
 *   <li><b>Uncommitted:</b> Changes saved to database but transaction not committed
 *       (stamps have time = Long.MAX_VALUE)</li>
 *   <li><b>Committed:</b> Transaction committed, stamps updated to actual time</li>
 *   <li><b>Rollback:</b> Uncommitted changes discarded, transaction cancelled</li>
 * </ol>
 * <p>Transaction state is exposed via observable properties, enabling UI components to react
 * to state changes automatically.
 *
 * @see ObservableEntity
 * @see ObservableEntityVersion.Editable
 * @see ObservableField.Editable
 * @see ObservableStamp
 * @see ObservableEntityHandle
 * @see Transaction
 */
public final class ObservableComposer {

    private static final Logger LOG = LoggerFactory.getLogger(ObservableComposer.class);

    private final ViewCalculator viewCalculator;
    private final long authorNid;
    private final long moduleNid;
    private final long pathNid;
    private final State defaultState;
    private final String transactionComment;

    private Transaction transaction;
    private final List<ObservableEntityVersion.Editable<?, ?, ?>> trackedEditables = new ArrayList<>();
    /**
     * The components this composer's builders made new in the open transaction, by nid. A builder
     * wraps its record in an observable before the record is written (by {@link EntityComposer#save()},
     * or by an editable save of a change), and {@link #commit()} refuses while one is unwritten.
     */
    private final Map<Long, ObservableEntity<?>> newComponents = new LinkedHashMap<>();
    /** Leaves its work pending for the person and continues pending work (see {@link #joinPendingWork()}). */
    private boolean joinsPendingWork;

    private final ReadOnlyObjectWrapper<TransactionState> transactionStateProperty =
            new ReadOnlyObjectWrapper<>(this, "transactionState", TransactionState.NONE);

    private final ReadOnlyBooleanWrapper hasUncommittedChangesProperty =
            new ReadOnlyBooleanWrapper(this, "hasUncommittedChanges", false);

    /**
     * Transaction state enumeration for UI binding.
     */
    public enum TransactionState {
        /** No active transaction */
        NONE,
        /** Transaction created, changes saved but not committed */
        UNCOMMITTED,
        /** Transaction committed successfully */
        COMMITTED,
        /** Transaction rolled back */
        ROLLED_BACK
    }

    /**
     * Initializes a new instance of the ObservableComposer with specific STAMP coordinates and transaction comment.
     *
     * @param viewCalculator the StampCalculator instance used for calculations; must not be null
     * @param authorNid the NID of the author; identifies the author for the transaction
     * @param moduleNid the NID of the module; identifies the module for the transaction
     * @param pathNid the NID of the path; identifies the path for the transaction
     * @param defaultState the default state for entities (typically State.ACTIVE); must not be null
     * @param transactionComment an optional descriptive comment for the transaction
     */
    private ObservableComposer(ViewCalculator viewCalculator, long authorNid, long moduleNid, long pathNid, State defaultState, String transactionComment) {
        requireJavaFXThread();
        this.viewCalculator = Objects.requireNonNull(viewCalculator, "stampCalculator cannot be null");
        this.authorNid = Nid.validate(authorNid);
        this.moduleNid = Nid.validate(moduleNid);
        this.pathNid = Nid.validate(pathNid);
        this.defaultState = Objects.requireNonNull(defaultState, "defaultState cannot be null");
        this.transactionComment = transactionComment;
    }

    /**
     * Creates a new ObservableComposer with the specified STAMP coordinates.
     * <p>     * This static factory method provides a convenient way to create a composer without
     * needing to extract NIDs from EntityFacades manually.
     *
     * @param viewCalculator
     * @param state          the default state for entities (typically State.ACTIVE)
     * @param author         the author entity (use EntityHandle for canonical reference)
     * @param module         the module entity (use EntityHandle for canonical reference)
     * @param path           the path entity (use EntityHandle for canonical reference)
     * @return a new ObservableComposer instance
     * @throws NullPointerException if any parameter is null
     */
    public static ObservableComposer create(ViewCalculator viewCalculator, State state, EntityFacade author, EntityFacade module, EntityFacade path) {
        return create(viewCalculator, state, author, module, path, "");
    }

    /**
     * Creates a new ObservableComposer with the specified STAMP coordinates and transaction comment.
     * <p>     * The transaction comment is used to identify the transaction for debugging and logging purposes.
     *
     * @param viewCalculator
     * @param state              the default state for entities (typically State.ACTIVE)
     * @param author             the author entity (use EntityHandle for canonical reference)
     * @param module             the module entity (use EntityHandle for canonical reference)
     * @param path               the path entity (use EntityHandle for canonical reference)
     * @param transactionComment optional descriptive comment for the transaction
     * @return a new ObservableComposer instance
     * @throws NullPointerException if any parameter except transactionComment is null
     */
    public static ObservableComposer create(ViewCalculator viewCalculator, State state, EntityFacade author, EntityFacade module, EntityFacade path, String transactionComment) {
        return new ObservableComposer(
                viewCalculator,
                author.nid(),
                module.nid(),
                path.nid(),
                state,
                transactionComment == null ? "" : transactionComment
        );
    }

    /**
     * Makes this composer one whose work is left pending until the person publishes or discards
     * it, as a window's edits and the assistant's changes are, and one that continues such work
     * (IKE-Network/ike-issues#1326). Its transaction is {@linkplain Transaction#leavePending() left
     * pending}. About to edit a component whose pending version, under this composer's author,
     * module and path, belongs to another transaction left pending, it continues that transaction
     * rather than opening a second one beside it, where two uncommitted versions of one component
     * would commit in no fixed order: with nothing written yet, it takes that transaction over;
     * with work of its own, it {@linkplain Transaction#moveInto moves} its work into that
     * transaction first. Either way the edit lands on the pending version's own stamp, so the edit
     * replaces the pending version, and one commit or discard settles both.
     *
     * <p>A composer whose work is committed at once must not join: its commit would publish
     * pending work the person has not reviewed. Call before the first edit.
     *
     * @return this composer
     */
    public ObservableComposer joinPendingWork() {
        this.joinsPendingWork = true;
        if (transaction != null) {
            transaction.leavePending();
        }
        return this;
    }

    /**
     * Creates a snapshot of the specified entity using the composer's view calculator.
     * <p>     * Convenience method that eliminates the need to extract the view calculator separately.
     *
     * @param entity the observable entity to snapshot
     * @return view-specific snapshot of the entity
     */
    public ObservableConceptSnapshot snapshot(ObservableConcept entity) {
        return new ObservableConceptSnapshot(viewCalculator, entity);
    }

    /**
     * Creates a snapshot of the specified semantic entity.
     */
    public ObservableSemanticSnapshot snapshot(ObservableSemantic entity) {
        return new ObservableSemanticSnapshot(viewCalculator, entity);
    }

    /**
     * Creates a snapshot of the specified pattern entity.
     */
    public ObservablePatternSnapshot snapshot(ObservablePattern entity) {
        return new ObservablePatternSnapshot(viewCalculator, entity);
    }

    /**
     * Creates a snapshot of the specified pattern entity.
     */
    public ObservableStampSnapshot snapshot(ObservableStamp entity) {
        return new ObservableStampSnapshot(viewCalculator, entity);
    }
    /**
     * Creates a snapshot by NID, automatically determining entity type.
     * <p>     * Uses {@link ObservableEntityHandle} internally for type-safe snapshot creation.
     *
     * @param nid the NID of the entity to snapshot
     * @return snapshot of the entity, or empty if entity doesn't exist
     */
    public Optional<? extends ObservableEntitySnapshot<?, ?>> snapshot(long nid) {
        ObservableEntityHandle handle = ObservableEntityHandle.get(nid);
        if (handle.isPresent()) {
            return Optional.of(switch (handle.expectEntity()) {
                case ObservableConcept concept -> snapshot(concept);
                case ObservableSemantic semantic -> snapshot(semantic);
                case ObservablePattern pattern -> snapshot(pattern);
                case ObservableStamp stamp -> snapshot(stamp);
            });
        }
        return Optional.empty();
    }

    /**
     * Creates a new builder for ObservableComposer.
     * <p>     * Note: Consider using the static factory methods {@link #create(ViewCalculator, State, EntityFacade, EntityFacade, EntityFacade)}
     * for a more concise API.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns the observable property for transaction state.
     * UI components can bind to this property to react to transaction lifecycle changes.
     */
    public ReadOnlyObjectProperty<TransactionState> transactionStateProperty() {
        return transactionStateProperty.getReadOnlyProperty();
    }

    /**
     * Returns the current transaction state.
     */
    public TransactionState getTransactionState() {
        return transactionStateProperty.get();
    }

    /**
     * Returns the observable property indicating if there are uncommitted changes: whether this
     * composer tracks an editable version the next {@link #commit()} would publish. It becomes true
     * when an entity is first opened for editing, before anything is saved, and false on commit,
     * on cancel, or when {@link #discardUnsavedEdits(long)} drops the last tracked entity. Whether
     * one editable version holds an edit not yet saved is
     * {@link ObservableEntityVersion.Editable#hasUnsavedChanges()}.
     */
    public ReadOnlyBooleanProperty hasUncommittedChangesProperty() {
        return hasUncommittedChangesProperty.getReadOnlyProperty();
    }

    /**
     * Returns true if there are uncommitted changes.
     */
    public boolean hasUncommittedChanges() {
        return hasUncommittedChangesProperty.get();
    }

    /**
     * Creates a composer for a new concept entity.
     * <p>     * For a unified API that automatically handles existing entities, use {@link #composeConcept(PublicId)}.
     *
     * @return a new concept composer
     */
    private ObservableConceptBuilder createConceptBuilder() {
        requireJavaFXThread();
        ensureTransaction();
        return new ObservableConceptBuilder(this);
    }

    /**
     * Creates a composer for a new semantic entity.
     * <p>     * For a unified API that automatically handles existing entities, use {@link #composeSemantic(PublicId, EntityFacade, PatternFacade)}.
     *
     * @param referencedComponent the component this semantic references
     * @param pattern the pattern defining the semantic's structure
     * @return a new semantic composer
     */
    private ObservableSemanticBuilder createSemanticBuilder(EntityFacade referencedComponent, PatternFacade pattern) {
        requireJavaFXThread();
        ensureTransaction();
        return switch (referencedComponent) {
            case null -> throw new IllegalArgumentException("referencedComponent cannot be null");
            case ObservableEntity observableEntity -> new ObservableSemanticBuilder(this, observableEntity, pattern.nid());
            case Entity entity -> new ObservableSemanticBuilder(this, ObservableEntity.packagePrivateGet(entity), pattern.nid());
            case EntityFacade entityFacade -> new ObservableSemanticBuilder(this, ObservableEntity.packagePrivateGet(entityFacade.nid()), pattern.nid());
        };
    }

    /**
     * Creates a composer for a new pattern entity.
     * <p>     * For a unified API that automatically handles existing entities, use {@link #composePattern(PublicId)}.
     *
     * @return a new pattern composer
     */
    private ObservablePatternBuilder createPatternBuilder() {
        requireJavaFXThread();
        ensureTransaction();
        return new ObservablePatternBuilder(this);
    }

    /**
     * Creates a unified composer for a concept entity.
     * <p>     * This is the primary API for working with concepts in ObservableComposer. It automatically
     * determines whether to create a new entity or edit an existing one based on the PublicId.
     * <p>     * <b>Usage:</b>
     * <pre>{@code
     * // If entity with publicId exists, it will be edited; otherwise a new one is created
     * EntityComposer<ObservableConceptVersion.Editable, ObservableConcept> composer =
     *     observableComposer.composeConcept(myPublicId);
     *
     * // Work with the entity without knowing if it's new or existing
     * ObservableConceptVersion.Editable editable = composer.getEditableVersion();
     * editable.editableStateProperty().set(State.ACTIVE);
     * composer.save();
     * }</pre>
     *
     * @param publicId the PublicId of the concept; if an entity with this ID exists, it will be edited,
     *                 otherwise a new entity with this ID will be created
     * @return a unified concept composer
     * @throws IllegalArgumentException if the PublicId exists but does not correspond to a concept
     */
    public EntityComposer<ObservableConceptVersion.Editable, ObservableConcept> composeConcept(PublicId publicId) {
        requireJavaFXThread();
        ensureTransaction();
        Objects.requireNonNull(publicId, "publicId cannot be null");
        // Ensure we generate a nid using the Concept's Pattern public ID.
        // Required for the RocksDB approach
        ScopedValue.where(SCOPED_PATTERN_PUBLICID_FOR_NID, EntityBinding.Concept.pattern().publicId())
                .call(() -> PrimitiveData.nid(publicId));

        ObservableEntityHandle entityHandle = ObservableEntityHandle.get(publicId);
        if (hasNoVersions(entityHandle)) {
            return createConceptBuilder().publicId(publicId);
        }
        ObservableConcept concept = entityHandle.asConcept()
                .orElseThrow(() -> new IllegalArgumentException("PublicId does not correspond to a concept"));
        return editConcept(concept);
    }

    /**
     * Whether there is nothing of the component to edit: it is absent, or its only versions were
     * rolled back, which leaves the record with none. Either way it is written new, so a write that
     * failed can be made again under the same identity.
     */
    private static boolean hasNoVersions(ObservableEntityHandle handle) {
        return handle.asEntity().map(entity -> entity.versions().isEmpty()).orElse(true);
    }

    /**
     * Internal method to create an editor for an existing concept.
     */
    private ObservableConceptEditor editConcept(ObservableConcept concept) {
        return new ObservableConceptEditor(this, concept);
    }

    /**
     * Creates a unified composer for a semantic entity by PublicId.
     * <p>     * This is the primary API for working with semantics in ObservableComposer. It automatically
     * determines whether to create a new entity or edit an existing one based on the PublicId.
     *
     * @param publicId the PublicId of the semantic; if an entity with this ID exists, it will be edited,
     *                 otherwise a new entity with this ID will be created
     * @param referencedComponent the component this semantic references (required if creating new)
     * @param pattern the pattern defining the semantic's structure (required if creating new)
     * @return a unified semantic composer
     * @throws IllegalArgumentException if the PublicId exists but does not correspond to a semantic
     */
    public EntityComposer<ObservableSemanticVersion.Editable, ObservableSemantic> composeSemantic(
            PublicId publicId, EntityFacade referencedComponent, PatternFacade pattern) {
        requireJavaFXThread();
        ensureTransaction();
        Objects.requireNonNull(publicId, "publicId cannot be null");
        Objects.requireNonNull(referencedComponent, "referencedComponent cannot be null");
        Objects.requireNonNull(pattern, "pattern cannot be null");

        // Ensure we generate a semantic nid using the pattern public ID.
        // Required for the RocksDB approach
        ScopedValue.where(SCOPED_PATTERN_PUBLICID_FOR_NID, pattern.publicId())
                    .call(() -> PrimitiveData.nid(publicId));

        ObservableEntityHandle entityHandle = ObservableEntityHandle.get(publicId);
        if (hasNoVersions(entityHandle)) {
            return createSemanticBuilder(referencedComponent, pattern).publicId(publicId);
        }
        ObservableSemantic semantic = entityHandle.asSemantic()
                .orElseThrow(() -> new IllegalArgumentException("PublicId does not correspond to a semantic"));
        return editSemantic(semantic);
    }

    /**
     * Creates a unified composer for a semantic entity by PublicId, its version saved in the given
     * state rather than this composer's default. A composer whose default is
     * {@link State#ACTIVE} retires a semantic this way in the same transaction as its other edits,
     * so one commit publishes both: an edit of a concept's descriptions that retires one of them,
     * say. The transaction keeps a stamp for each state ({@link Transaction#getStamp}).
     *
     * @param publicId            the PublicId of the semantic; if an entity with this ID exists, it
     *                            will be edited, otherwise a new entity with this ID will be created
     * @param referencedComponent the component this semantic references (required if creating new)
     * @param pattern             the pattern defining the semantic's structure (required if creating new)
     * @param state               the state its version is saved in
     * @return a unified semantic composer
     * @throws IllegalArgumentException if the PublicId exists but does not correspond to a semantic
     */
    public EntityComposer<ObservableSemanticVersion.Editable, ObservableSemantic> composeSemantic(
            PublicId publicId, EntityFacade referencedComponent, PatternFacade pattern, State state) {
        Objects.requireNonNull(state, "state cannot be null");
        EntityComposer<ObservableSemanticVersion.Editable, ObservableSemantic> composer =
                composeSemantic(publicId, referencedComponent, pattern);
        return switch (composer) {
            case ObservableSemanticEditor editor -> new ObservableSemanticEditor(this, editor.semantic, state);
            case ObservableSemanticBuilder builder -> {
                builder.state(state);
                yield builder;
            }
            default -> throw new IllegalStateException("Unexpected semantic composer: " + composer);
        };
    }

    /**
     * Creates a unified composer for a semantic entity by PublicId, its version saved in the given
     * module rather than this composer's, in the same transaction, so one commit publishes both
     * modules' work: a concept written in its own module with a new version of a semantic that
     * stays in the semantic's, say. The transaction keeps a stamp for each module
     * ({@link Transaction#getStamp}). Pending work on the entity is continued under the given
     * module ({@link #joinPendingWork()}).
     *
     * @param publicId            the PublicId of the semantic; if an entity with this ID exists, it
     *                            will be edited, otherwise a new entity with this ID will be created
     * @param referencedComponent the component this semantic references (required if creating new)
     * @param pattern             the pattern defining the semantic's structure (required if creating new)
     * @param module              the module its version is saved in
     * @return a unified semantic composer
     * @throws IllegalArgumentException if the PublicId exists but does not correspond to a semantic
     */
    public EntityComposer<ObservableSemanticVersion.Editable, ObservableSemantic> composeSemanticInModule(
            PublicId publicId, EntityFacade referencedComponent, PatternFacade pattern, EntityFacade module) {
        Objects.requireNonNull(module, "module cannot be null");
        EntityComposer<ObservableSemanticVersion.Editable, ObservableSemantic> composer =
                composeSemantic(publicId, referencedComponent, pattern);
        return switch (composer) {
            case ObservableSemanticEditor editor -> new ObservableSemanticEditor(this, editor.semantic, defaultState, module.nid());
            case ObservableSemanticBuilder builder -> {
                builder.module = module.nid();
                yield builder;
            }
            default -> throw new IllegalStateException("Unexpected semantic composer: " + composer);
        };
    }

    /**
     * Returns a list of field values.
     * @param patternVersion Pattern Version containing the field definitions
     * @return Returns a list of default values.
     * @param <T> T is of type List
     */
    public static <T extends List<Object>> T generateDefaultFieldValues(PatternEntityVersion patternVersion) {
        MutableList<Object> fieldsValues = Lists.mutable.ofInitialCapacity(patternVersion.fieldDefinitions().size());
        patternVersion.fieldDefinitions().forEach(f -> {
            if (f.dataTypeNid() == COMPONENT_FIELD.nid()) {
                fieldsValues.add(defaultComponentFieldValue());
            } else if (f.dataTypeNid() == STRING.nid()) {
                fieldsValues.add("");
            } else if (f.dataTypeNid() == INTEGER_FIELD.nid()) {
                fieldsValues.add(0);
            } else if (f.dataTypeNid() == FLOAT_FIELD.nid()) {
                fieldsValues.add(0.0F);
            } else if (f.dataTypeNid() == BOOLEAN_FIELD.nid()) {
                fieldsValues.add(false);
            } else if (f.dataTypeNid() == COMPONENT_ID_LIST_FIELD.nid()) {
                fieldsValues.add(LongIds.list.empty());
            } else if (f.dataTypeNid() == COMPONENT_ID_SET_FIELD.nid()) {
                fieldsValues.add(LongIds.set.empty());
            } else if (f.dataTypeNid() == IMAGE_FIELD.nid()) {
                // create empty byte array to save in DB implies blank image
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte [] ba = bos.toByteArray();
                fieldsValues.add(ba);
            } else if (f.dataTypeNid() == DITREE_FIELD.nid()) {
                // An empty logical definition (definition root vertex only). A null DiTree cannot
                // be serialized (EntityRecordFactory.writeField rejects null field values), so a
                // newly built semantic record must start from a real, empty tree.
                fieldsValues.add(emptyDiTree());
            } else if (f.dataTypeNid() == BYTE_ARRAY_FIELD.nid()) {
                //TODO: We're using BYTE_ARRAY for the moment for Image data type
                //TODO: using IMAGE_FIELD would require more comprehensive changes to our schema (back end)
                //TODO: We can come back later to this when for instance we need BYTE_ARRAY for something else other than Image
                // The NULL value will not work since the object requires to be NON-NULL
                fieldsValues.add(null);
            } else {
                // Any unsupported fields will be null value in the list. This will keep things aligned where the ui
                // controls and values would be the same number.
                fieldsValues.add(null);
            }
        });
        return (T) fieldsValues;
    }

    /**
     * The value a new component field starts with: the blank concept as an {@link EntityProxy}.
     * Field values reach the component controls through untyped lists, so the seed must be the
     * form those controls hold, never the {@code KometConcept} enum itself.
     *
     * @return the blank concept, as a proxy
     */
    @SuppressWarnings("facade-check") // the component controls hold proxies; see above
    public static EntityProxy.Concept defaultComponentFieldValue() {
        return BLANK_CONCEPT.toProxy();
    }

    /**
     * Whether a field value is the one {@link #generateDefaultFieldValues} starts a field of its type
     * with — nothing has been entered yet: the blank concept for a component field, an empty string,
     * zero, {@code false}, an empty component collection, an empty byte array, an empty logical
     * definition (the root vertex only), or {@code null} for a data type with no starting value.
     *
     * @param value the field value to test
     * @return whether the value is a field's starting value rather than something entered
     */
    public static boolean isDefaultFieldValue(Object value) {
        return switch (value) {
            case null -> true;
            case EntityFacade entity -> PublicId.equals(entity.publicId(), BLANK_CONCEPT.publicId());
            case String text -> text.isEmpty();
            case Integer number -> number == 0;
            case Float number -> number == 0.0F;
            case Boolean flag -> !flag;
            case LongIdCollection ids -> ids.isEmpty();
            case byte[] bytes -> bytes.length == 0;
            case DiTreeEntity tree -> tree.vertexCount() <= 1;
            default -> false;
        };
    }

    /**
     * An empty logical definition — the definition root vertex with no sets — the default value
     * of a DiTree field on a newly built semantic.
     */
    private static DiTreeEntity emptyDiTree() {
        return switch (new LogicalExpressionBuilder().build().sourceGraph()) {
            case DiTreeEntity tree -> tree;
            case DiTreeEntity.Builder treeBuilder -> treeBuilder.build();
            default -> throw new IllegalStateException("Unexpected source graph type");
        };
    }

    /**
     * Internal method to create an editor for an existing semantic.
     */
    private ObservableSemanticEditor editSemantic(ObservableSemantic semantic) {
        return new ObservableSemanticEditor(this, semantic, defaultState);
    }

    /**
     * Creates a unified composer for a pattern entity by PublicId.
     * <p>     * This is the primary API for working with patterns in ObservableComposer. It automatically
     * determines whether to create a new entity or edit an existing one based on the PublicId.
     *
     * @param publicId the PublicId of the pattern; if an entity with this ID exists, it will be edited,
     *                 otherwise a new entity with this ID will be created
     * @return a unified pattern composer
     * @throws IllegalArgumentException if the PublicId exists but does not correspond to a pattern
     */
    public EntityComposer<ObservablePatternVersion.Editable, ObservablePattern> composePattern(PublicId publicId) {
        requireJavaFXThread();
        ensureTransaction();
        Objects.requireNonNull(publicId, "publicId cannot be null");
        // Ensure we generate a nid using the Pattern's Pattern public ID.
        // Required for the RocksDB approach
        ScopedValue.where(SCOPED_PATTERN_PUBLICID_FOR_NID, EntityBinding.Pattern.pattern().publicId())
                    .call(() -> PrimitiveData.nid(publicId));

        ObservableEntityHandle entityHandle = ObservableEntityHandle.get(publicId);
        // A pattern whose only version was discarded is written new, as a concept and a semantic are.
        if (hasNoVersions(entityHandle)) {
            return createPatternBuilder().publicId(publicId);
        }
        ObservablePattern pattern = entityHandle.asPattern()
                .orElseThrow(() -> new IllegalArgumentException("PublicId does not correspond to a pattern"));
        return editPattern(pattern);
    }

    /**
     * Internal method to create an editor for an existing pattern.
     */
    private ObservablePatternEditor editPattern(ObservablePattern pattern) {
        return new ObservablePatternEditor(this, pattern);
    }

    /**
     * Commits the current transaction, finalizing all changes.
     * After commit, all {@link ObservableStamp} instances transition from uncommitted to committed state,
     * and UI components bound to stamp properties will automatically update.
     * <p>
     * A component a builder of this composer made new is written by its composer's
     * {@link EntityComposer#save()}, or by the save of a change in its editable version, which
     * this commit makes for every pending edit. A new component that neither wrote, such as a
     * concept whose composer was never saved, has no version in the store, and committing would
     * lose it without a word, so the commit refuses. Nothing is committed then and the transaction
     * stays open: save the component's composer and commit again, drop it with
     * {@link #discardUnsavedEdits(long)}, or {@link #cancel()} the composer.
     *
     * @throws IllegalStateException if a new component composed in the transaction has no version
     *         in the store
     */
    public void commit() {
        requireJavaFXThread();
        followContinuation();
        if (transaction == null) {
            return;
        }
        if (!transaction.isOpen()) {
            transactionEndedElsewhere();
            return;
        }

        // Save every pending edit while the transaction is still open. The first editable's commit
        // ends the shared transaction, and an editable saved after that opens a transaction of its
        // own, leaving a second version beside the one this commit finalizes.
        for (ObservableEntityVersion.Editable<?, ?, ?> editable : trackedEditables) {
            if (editable.hasUnsavedChanges()) {
                editable.save();
            }
        }
        List<ObservableEntity<?>> unwritten = unwrittenNewComponents();
        if (!unwritten.isEmpty()) {
            throw unwrittenRefusal(unwritten);
        }
        for (ObservableEntityVersion.Editable<?, ?, ?> editable : trackedEditables) {
            editable.commit();
        }

        // Commit the transaction
        transaction.commit();

        // Update state properties
        transactionStateProperty.set(TransactionState.COMMITTED);
        hasUncommittedChangesProperty.set(false);

        // Clear transaction
        transaction = null;
        trackedEditables.clear();
        newComponents.clear();
    }

    /**
     * Rolls back the current transaction, discarding all uncommitted changes.
     * All {@link ObservableEntityVersion.Editable} instances are reset to their original state.
     */
    public void rollback() {
        requireJavaFXThread();
        followContinuation();
        if (transaction == null) {
            return;
        }
        if (!transaction.isOpen()) {
            transactionEndedElsewhere();
            return;
        }

        // Reset all tracked editable versions
        for (ObservableEntityVersion.Editable<?, ?, ?> editable : trackedEditables) {
            editable.reset();
        }

        // Cancel the transaction
        transaction.cancel();

        // Update state properties
        transactionStateProperty.set(TransactionState.ROLLED_BACK);
        hasUncommittedChangesProperty.set(false);

        // Clear transaction
        transaction = null;
        trackedEditables.clear();
        newComponents.clear();
    }

    /**
     * Cancels the current transaction without rolling back changes.
     * This is useful when you want to discard the transaction but keep the changes in memory.
     */
    public void cancel() {
        requireJavaFXThread();
        followContinuation();
        if (transaction != null) {
            if (transaction.isOpen()) {
                transaction.cancel();
            }
            transaction = null;
            transactionStateProperty.set(TransactionState.NONE);
            hasUncommittedChangesProperty.set(false);
            trackedEditables.clear();
            newComponents.clear();
        }
    }

    /**
     * Lets go of a transaction that was ended elsewhere: the journal's unpublished-changes panel
     * publishes or discards every open transaction, this composer's among them. Its versions are
     * final either way, so nothing tracked is saved or committed again; the composer reports no
     * uncommitted changes and starts a new transaction at its next edit.
     */
    private void transactionEndedElsewhere() {
        transaction = null;
        trackedEditables.clear();
        newComponents.clear();
        transactionStateProperty.set(TransactionState.NONE);
        hasUncommittedChangesProperty.set(false);
    }

    /**
     * Lets go of this composer's transaction when it was ended elsewhere, now rather than at the
     * composer's next edit, so that what follows the composer's state (a window's Publish button)
     * follows the publish or discard as it happens.
     *
     * @return true when the transaction had been ended elsewhere and was let go of
     */
    public boolean releaseTransactionEndedElsewhere() {
        requireJavaFXThread();
        followContinuation();
        if (transaction == null || transaction.isOpen()) {
            return false;
        }
        transactionEndedElsewhere();
        return true;
    }

    /**
     * Stops tracking one entity's editable versions, leaving the transaction's edits to every
     * other entity in place: the next {@link #commit()} neither saves what those editable versions
     * hold unsaved nor commits them. A version the entity already saved uncommitted in the open
     * transaction stays and commits with the transaction, as any saved version does. When nothing
     * of the entity was saved in the transaction, the entity leaves it too, so an entity merely
     * opened for editing ({@link EntityComposer#getEditableVersion()}) no longer counts as an
     * uncommitted change ({@link #hasUncommittedChangesProperty()}).
     * <p>
     * The editable versions themselves are left as they are: canonical per stamp
     * ({@link ObservableEntityVersion.Editable}), they come back from the cache still holding the
     * unsaved edits, so a caller that shows them again puts their fields back first.
     * <p>
     * A new component of this composer that was never saved has nothing in the store: it leaves
     * the transaction, and {@link #commit()} no longer refuses on its account.
     *
     * @param entityNid the entity whose unsaved edits are dropped
     */
    public void discardUnsavedEdits(long entityNid) {
        requireJavaFXThread();
        followContinuation();
        if (transaction == null) {
            return;
        }
        trackedEditables.removeIf(editable -> editable.getObservableChronology().nid() == entityNid);
        ObservableEntity<?> composedNew = newComponents.remove(entityNid);
        Entity<?> entity = composedNew == null
                ? EntityHandle.get(entityNid).expectEntity()
                : EntityHandle.get(entityNid).orNull();
        if (entity == null) {
            transaction.removeComponent(composedNew);
        } else if (versionsSavedInTransaction(entity).isEmpty()) {
            transaction.removeComponent(entity);
        }
        hasUncommittedChangesProperty.set(!trackedEditables.isEmpty());
    }

    /**
     * Withdraws the version of one entity saved in this composer's open transaction, leaving the
     * transaction's versions of every other entity in place: the counterpart of
     * {@link #discardUnsavedEdits(long)} for a version already {@linkplain EntityComposer#save() saved}.
     * The store merges an entity's versions by stamp and the transaction's stamp is shared, so the
     * version cannot simply be dropped: {@link CancelVersionTask} moves it out of this transaction
     * into a single-version transaction of its own and cancels it there, and the store gives up its
     * version under the shared stamp in the same write
     * ({@link dev.ikm.tinkar.entity.EntityService#putEntityReplacingVersion}). The next
     * {@link #commit()} does not commit it; an {@link ObservableEntity} read afterwards does not
     * hold it, and the canonical one, when one is held, drops it.
     * <p>
     * What the entity held before this transaction stays: what is withdrawn is this transaction's
     * edit of it, or, for an entity the transaction created, the entity itself. A semantic's or a
     * pattern's version is withdrawn; a concept's is not ({@link CancelVersionTask} does not move one).
     * When the withdrawn version was the transaction's only one, the transaction itself is canceled
     * and the composer starts a new one at its next edit.
     *
     * @param entityNid the semantic or pattern whose version saved in this transaction is withdrawn
     * @return true when a version was withdrawn; false when the transaction saved none of the
     *         entity, in which case only its unsaved edits are discarded
     * @throws IllegalArgumentException if the entity is a concept or a stamp
     */
    public boolean withdraw(long entityNid) {
        requireJavaFXThread();
        followContinuation();
        if (transaction == null) {
            return false;
        }
        if (newComponents.containsKey(entityNid) && EntityHandle.get(entityNid).isAbsent()) {
            // Composed new and never saved: nothing of it was written to withdraw.
            discardUnsavedEdits(entityNid);
            return false;
        }
        Entity<?> entity = EntityHandle.get(entityNid).expectEntity();
        List<EntityVersion> saved = versionsSavedInTransaction(entity);
        if (saved.isEmpty()) {
            discardUnsavedEdits(entityNid);
            return false;
        }
        trackedEditables.removeIf(editable -> editable.getObservableChronology().nid() == entityNid);
        // Withdrawn, it is no longer this composer's to write: the commit does not wait for it.
        newComponents.remove(entityNid);
        for (EntityVersion version : saved) {
            CancelVersionTask cancel = switch (version) {
                case SemanticVersionRecord semanticVersion -> new CancelVersionTask(semanticVersion);
                case PatternVersionRecord patternVersion -> new CancelVersionTask(patternVersion);
                default -> throw new IllegalArgumentException("Only a semantic's or a pattern's version is withdrawn: "
                        + EntityText.diagnostic(version));
            };
            try {
                cancel.call();
            } catch (Exception e) {
                throw new IllegalStateException("Could not withdraw " + EntityText.diagnostic(version), e);
            }
            // The stamp lives on while the transaction does, so an edit of the entity under it starts anew.
            ObservableEntityVersion.forgetEditable(entityNid, version.stampNid());
        }
        // The canonical observable, when one is held, drops the withdrawn version.
        ObservableEntity.refresh(entityNid);
        if (transaction.isOpen() && !holdsSavedVersions(transaction)) {
            // Nothing saved is left in it: end it, as CancelVersionTask does a transaction it empties.
            transaction.cancel();
        }
        if (!transaction.isOpen()) {
            transaction = null;
            trackedEditables.clear();
            newComponents.clear();
            transactionStateProperty.set(TransactionState.ROLLED_BACK);
        }
        hasUncommittedChangesProperty.set(!trackedEditables.isEmpty());
        return true;
    }

    /** Whether any component of the transaction still has a version saved uncommitted in it. */
    private boolean holdsSavedVersions(Transaction open) {
        boolean[] holds = {false};
        open.forEachComponentInTransaction(nid -> {
            // The transaction's own stamps are components of it too, and hold no saved edit.
            if (!holds[0] && EntityHandle.get(nid).orNull() instanceof Entity<?> component
                    && !(component instanceof StampEntity<?>)
                    && !versionsSavedInTransaction(component).isEmpty()) {
                holds[0] = true;
            }
        });
        return holds[0];
    }

    /** The entity's versions saved uncommitted on a stamp of this composer's open transaction. */
    private List<EntityVersion> versionsSavedInTransaction(Entity<?> entity) {
        List<EntityVersion> saved = new ArrayList<>();
        for (EntityVersion version : entity.versions()) {
            if (version.uncommitted()
                    && Transaction.forStamp(version.stamp().publicId()).filter(t -> t == transaction).isPresent()) {
                saved.add(version);
            }
        }
        return saved;
    }

    /**
     * Creates or retrieves an observable stamp for the current author/module/path/state.
     */
    ObservableStamp createStamp(State state, Entity<?> entity) {
        return createStamp(state, getModuleNid(), entity);
    }

    /**
     * Creates or retrieves an observable stamp for the current author/path/state in the given module.
     */
    ObservableStamp createStamp(State state, long module, Entity<?> entity) {
        if (entity != null) {
            if (joinsPendingWork) {
                continuePendingWork(module, entity);
            } else {
                adoptRebuiltTransaction(state, module, entity);
            }
        }
        StampEntity stampEntity = transaction.getStampForEntities(
            state,
            getAuthorNid(),
            module,
            getPathNid(),
            entity  // Pass the entity to ensure canonical stamp
        );
        return ObservableEntity.packagePrivateGetStamp(stampEntity);
    }

    /**
     * Continues work a restart interrupted (IKE-Network/ike-issues#1308). When this composer has
     * written nothing yet, and the entity's pending version belongs to a transaction rebuilt from
     * its record, under this composer's author, module, path and state, the composer takes that
     * transaction over instead of opening a second one beside it: two uncommitted versions of one
     * component do not supersede each other, and the edit lands on the pending version's own stamp.
     * Committing or cancelling the composer then settles what the earlier session left, so a
     * window reopened after a restart publishes or discards its earlier work.
     *
     * @param state  the state of the stamp about to be made
     * @param module the module of the stamp about to be made
     * @param entity the existing component about to be edited
     */
    private void adoptRebuiltTransaction(State state, long module, Entity<?> entity) {
        if (transaction != null && transaction.stampsInTransactionCount() > 0) {
            return;
        }
        Transaction.rebuiltOwnerOfPendingVersion(entity.nid(), state, authorNid, module, pathNid).ifPresent(rebuilt -> {
            if (transaction != null && transaction != rebuilt) {
                transaction.cancel();       // empty: it had written nothing
            }
            transaction = rebuilt;
            transactionStateProperty.set(TransactionState.UNCOMMITTED);
        });
    }

    /**
     * Continues pending work on the entity about to be edited (see {@link #joinPendingWork()}):
     * the one other open transaction left pending that holds the entity's pending version under
     * this composer's author, module and path. With nothing written yet, the composer takes it
     * over; with work of its own, the composer moves that work into it, unless both hold a
     * pending version of one component, which leaves both as they are.
     *
     * @param module the module of the edit about to be made
     * @param entity the existing component about to be edited
     */
    private void continuePendingWork(long module, Entity<?> entity) {
        followContinuation();
        Transaction owner = Transaction.pendingOwnerOf(entity.nid(), authorNid, module, pathNid, transaction)
                .orElse(null);
        if (owner != null) {
            continueOwner(owner);
        }
    }

    /**
     * Continues the pending work that holds components this composer's work depends on without
     * editing them: a statement written to name a concept another change, not yet published,
     * writes. Published alone, the dependent work would publish a reference to a component that
     * is not, so it joins the change that holds the components, as an edit of one of them would
     * ({@link #joinPendingWork()}): with nothing written yet, the composer takes that change over;
     * with work of its own, it moves that work into it. One publish or discard then settles both.
     * Call before writing what depends on them.
     * <p>
     * Nothing changes, and false is returned, when the work cannot join: a component has a pending
     * version under another author, module or path than this composer's, or in a change not left
     * pending, or the components' pending versions belong to more than one change, or this
     * composer's work and that change hold pending versions of one component.
     *
     * @param components the components the work depends on
     * @return true when none of them has a pending version outside this composer's transaction
     * @throws IllegalStateException if this composer does not join pending work
     */
    public boolean continuePendingWorkOf(EntityFacade... components) {
        requireJavaFXThread();
        if (!joinsPendingWork) {
            throw new IllegalStateException("Only a composer that joins pending work continues it: "
                    + transactionComment);
        }
        followContinuation();
        if (transaction != null && !transaction.isOpen()) {
            transactionEndedElsewhere();
        }
        Transaction owner = null;
        for (EntityFacade component : components) {
            if (!(EntityHandle.get(component.nid()).orNull() instanceof Entity<?> entity)) {
                continue;
            }
            Transaction found = Transaction.pendingOwnerOf(entity.nid(), authorNid, moduleNid, pathNid, transaction)
                    .orElse(null);
            for (EntityVersion version : entity.versions()) {
                if (!version.uncommitted()) {
                    continue;
                }
                Transaction holder = Transaction.forVersion(version).orElse(null);
                if (transaction != null && holder == transaction) {
                    continue;
                }
                if (found == null || holder != found || (owner != null && owner != found)) {
                    return false;
                }
                owner = found;
            }
        }
        return owner == null || continueOwner(owner);
    }

    /**
     * Goes on in another change left pending: with nothing written yet, takes it over; with work
     * of its own, moves that work into it first.
     *
     * @param owner the change to continue
     * @return false when this composer's work and the owner hold pending versions of one
     *         component, which leaves both as they are
     */
    private boolean continueOwner(Transaction owner) {
        if (transaction == null || transaction.stampsInTransactionCount() == 0) {
            if (transaction != null) {
                transaction.cancel();       // empty: it had written nothing
            }
            transaction = owner;
            transactionStateProperty.set(TransactionState.UNCOMMITTED);
            return true;
        }
        long[] moved = transaction.componentNids();
        if (!transaction.moveInto(owner)) {
            return false;
        }
        for (long nid : moved) {
            ObservableEntity.refresh(nid);
        }
        continueIn(owner);
        transactionStateProperty.set(TransactionState.UNCOMMITTED);
        return true;
    }

    /**
     * Goes on in the transaction this composer's work was moved into, when another composer moved
     * it there ({@link Transaction#moveInto}): the tracked editable versions follow it.
     */
    private void followContinuation() {
        if (transaction != null && !transaction.isOpen() && transaction.continuation().isOpen()) {
            continueIn(transaction.continuation());
        }
    }

    private void continueIn(Transaction receiver) {
        transaction = receiver;
        for (ObservableEntityVersion.Editable<?, ?, ?> editable : trackedEditables) {
            editable.continueIn(receiver);
        }
    }

    /**
     * Tracks an editable version for automatic commit/rollback management.
     */
    void trackEditable(ObservableEntityVersion.Editable<?, ?, ?> editable) {
        trackedEditables.add(editable);
        hasUncommittedChangesProperty.set(true);
    }

    /**
     * Tracks a component one of this composer's builders made new, wrapped in an observable
     * before its record is written, so that {@link #commit()} refuses while the store holds none
     * of it.
     */
    void trackNewComponent(ObservableEntity<?> component) {
        newComponents.put(component.nid(), component);
    }

    /**
     * The new components of the open transaction that nothing has written: the store holds no
     * record of them, or a record with no version, as one whose only versions were rolled back.
     */
    private List<ObservableEntity<?>> unwrittenNewComponents() {
        List<ObservableEntity<?>> unwritten = new ArrayList<>();
        for (ObservableEntity<?> component : newComponents.values()) {
            if (EntityHandle.get(component.nid()).asEntity().map(stored -> stored.versions().isEmpty()).orElse(true)) {
                unwritten.add(component);
            }
        }
        return unwritten;
    }

    /** The refusal of a commit that would lose new components nothing has written. */
    private static IllegalStateException unwrittenRefusal(List<ObservableEntity<?>> unwritten) {
        StringBuilder components = new StringBuilder();
        for (ObservableEntity<?> component : unwritten) {
            if (!components.isEmpty()) {
                components.append(", ");
            }
            String kind = switch (component) {
                case ObservableConcept _ -> "concept";
                case ObservableSemantic _ -> "semantic";
                case ObservablePattern _ -> "pattern";
                case ObservableStamp _ -> "stamp";
            };
            components.append(kind).append(' ').append(component.publicId().idString());
        }
        return new IllegalStateException("Commit refused: the store holds no version of "
                + (unwritten.size() == 1 ? "a new component" : unwritten.size() + " new components")
                + " composed in this transaction and never saved: " + components
                + ". Save each one's composer (EntityComposer.save()), discard it (discardUnsavedEdits),"
                + " or cancel the composer; the transaction stays open.");
    }

    Transaction getTransaction() {
        return transaction;
    }

    /**
     * Gets or creates the underlying Transaction for advanced use cases.
     * <p>     * This method is intended for scenarios where direct Transaction access is needed,
     * such as creating stamps programmatically without using the Observable entity builders.
     * <p>     * <b>Note:</b> Direct transaction manipulation bypasses the Observable framework's
     * tracking and binding capabilities. Use the standard create/edit methods when possible.
     *
     * @return the Transaction instance, creating it if necessary
     */
    public Transaction getOrCreateTransaction() {
        ensureTransaction();
        return transaction;
    }

    long getAuthorNid() {
        return authorNid;
    }

    long getModuleNid() {
        return moduleNid;
    }

    long getPathNid() {
        return pathNid;
    }

    State getDefaultState() {
        return defaultState;
    }

    private void ensureTransaction() {
        followContinuation();
        if (transaction != null && !transaction.isOpen()) {
            // Ended elsewhere: published or discarded from the journal's unpublished-changes panel.
            // What it tracked is final; the next edit goes into a transaction of its own.
            transactionEndedElsewhere();
        }
        if (transaction == null) {
            transaction = transactionComment.isEmpty()
                ? Transaction.make()
                : Transaction.make(transactionComment);
            if (joinsPendingWork) {
                transaction.leavePending();
            }
            transactionStateProperty.set(TransactionState.UNCOMMITTED);
        }
    }

    private static void requireJavaFXThread() {
        if (!Platform.isFxApplicationThread()) {
            throw new RuntimeException("ObservableComposer must be used on JavaFX application thread");
        }
    }

    /**
     * Builder for ObservableComposer instances.
     */
    public static final class Builder {
        private ViewCalculator builderViewCalc;
        private EntityFacade author;
        private EntityFacade module;
        private EntityFacade path;
        private State defaultState = State.ACTIVE;
        private String transactionComment = "";
        private boolean joinPendingWork;

        private Builder() {}

        /**
         * Makes the composer one whose work is left pending and that continues pending work
         * (see {@link ObservableComposer#joinPendingWork()}).
         *
         * @return this builder for method chaining
         */
        public Builder joinPendingWork() {
            this.joinPendingWork = true;
            return this;
        }

        /**
         * Sets the author for all entities created by this composer.
         */
        public Builder viewCalculator(ViewCalculator viewCalculator) {
            this.builderViewCalc = Objects.requireNonNull(viewCalculator, "StampCalculator cannot be null");
            return this;
        }

        /**
         * Sets the author for all entities created by this composer.
         */
        public Builder author(EntityFacade author) {
            this.author = Objects.requireNonNull(author, "author cannot be null");
            return this;
        }

        /**
         * Sets the module for all entities created by this composer.
         */
        public Builder module(EntityFacade module) {
            this.module = Objects.requireNonNull(module, "module cannot be null");
            return this;
        }

        /**
         * Sets the path for all entities created by this composer.
         */
        public Builder path(EntityFacade path) {
            this.path = Objects.requireNonNull(path, "path cannot be null");
            return this;
        }

        /**
         * Sets the default state for new entities (default: ACTIVE).
         */
        public Builder defaultState(State defaultState) {
            this.defaultState = Objects.requireNonNull(defaultState, "defaultState cannot be null");
            return this;
        }

        /**
         * Sets an optional comment describing the transaction.
         * <p>         * This comment is used when creating the underlying {@link Transaction} and can be helpful
         * for debugging and logging purposes.
         *
         * @param transactionComment descriptive comment for the transaction (may be empty or null)
         * @return this builder for method chaining
         */
        public Builder transactionComment(String transactionComment) {
            this.transactionComment = transactionComment == null ? "" : transactionComment;
            return this;
        }

        /**
         * Builds the ObservableComposer instance.
         */
        public ObservableComposer build() {
            Objects.requireNonNull(builderViewCalc, "stampCalculator must be set");
            Objects.requireNonNull(author, "author must be set");
            Objects.requireNonNull(module, "module must be set");
            Objects.requireNonNull(path, "path must be set");

            ObservableComposer composer = new ObservableComposer(
                    builderViewCalc,
                    author.nid(),
                    module.nid(),
                    path.nid(),
                    defaultState,
                    transactionComment
            );
            return joinPendingWork ? composer.joinPendingWork() : composer;
        }
    }

    /**
     * Unified API for both editing existing entities and building new ones.
     * <p>     * This interface provides a consistent API regardless of whether you're creating
     * a new entity or modifying an existing one. Users don't need to know the difference.
     *
     * @param <V> the type of editable version (e.g., ObservableConceptVersion.Editable)
     * @param <E> the type of observable entity (e.g., ObservableConcept)
     */
    public interface EntityComposer<V extends ObservableEntityVersion.Editable<?, ?, ?>, E extends ObservableEntity<?>> {
        /**
         * Returns the editable version for UI binding.
         */
        V getEditableVersion();

        /**
         * Returns the observable entity being composed (built or edited).
         */
        E getEntity();

        /**
         * Saves changes as uncommitted.
         */
        void save();

        /**
         * Checks if there are unsaved changes.
         */
        boolean hasUnsavedChanges();
    }

    /**
     * Base class for entity builders.
     */
    public abstract static class EntityBuilder<T extends ObservableEntity<?>> {
        protected final ObservableComposer composer;
        protected State state;

        protected EntityBuilder(ObservableComposer composer) {
            this.composer = composer;
            this.state = composer.getDefaultState();
        }

        /**
         * Sets the state for this entity.
         */
        @SuppressWarnings("unchecked")
        public <B extends EntityBuilder<T>> B state(State state) {
            this.state = state;
            return (B) this;
        }

        /**
         * Builds the observable entity.
         */
        public abstract T build();

        /**
         * Saves the entity as uncommitted.
         */
        public abstract void save();
    }

    /**
     * Builder for creating NEW concept entities with fluent configuration.
     * <p>     * Use this when you need to create a brand new concept from scratch. The builder provides
     * a fluent API for configuring the concept before it's saved to the database.
     *
     * <p><b>When to Use Builder vs Editor</b>
     * <ul>
     *   <li><b>Use Builder</b> - When creating a NEW entity that doesn't exist yet</li>
     *   <li><b>Use Editor</b> - When modifying an EXISTING entity you already have</li>
     * </ul>
     *
     * <p><b>Unified API</b>
     * Both Builder and Editor provide the same core methods for consistency:
     * <ul>
     *   <li>{@link #getEditableVersion()} - Access editable version for UI binding</li>
     *   <li>{@link #getObservableConcept()} - Access the observable concept (after save/build)</li>
     *   <li>{@link #save()} - Save changes as uncommitted</li>
     *   <li>{@link #hasUnsavedChanges()} - Check if there are unsaved changes</li>
     * </ul>
     *
     * <p><b>Example Usage</b>
     * <pre>{@code
     * ObservableComposer composer = ObservableComposer.builder()
     *     .author(KernelConcept.USER)
     *     .module(KernelConcept.PRIMORDIAL_MODULE)
     *     .path(KernelConcept.DEVELOPMENT_PATH)
     *     .build();
     *
     * // Create a new concept
     * ObservableConceptBuilder builder = composer.createConceptBuilder();
     *
     * // Optional: set custom public ID
     * builder.publicId(PublicIds.of(myUuid));
     *
     * // Save as uncommitted (creates entity in database)
     * builder.save();
     *
     * // Now you can access the concept and its editable version
     * ObservableConcept concept = builder.getConcept();
     * ObservableConceptVersion.Editable editable = builder.getEditableVersion();
     *
     * // Use concept as reference for other entities
     * ObservableSemanticBuilder semantic =
     *     composer.createSemanticBuilder(KernelPattern.DESCRIPTION_PATTERN, concept);
     *
     * // Commit when ready
     * composer.commit();
     * }</pre>
     *
     * @see ObservableConceptEditor for editing existing concepts
     */
    private static final class ObservableConceptBuilder extends EntityBuilder<ObservableConcept>
            implements EntityComposer<ObservableConceptVersion.Editable, ObservableConcept> {
        private PublicId publicId;
        private ObservableConceptVersion.Editable editableVersion;
        private ObservableConcept observableConcept;
        private ConceptRecord conceptRecord;
        private ObservableStamp stampEntity;

        private ObservableConceptBuilder(ObservableComposer composer) {
            super(composer);
        }

        private void ensureInitialized() {
            if (observableConcept == null) {
                requireJavaFXThread();

                // Generate PublicId if not provided
                if (publicId == null) {
                    publicId = PublicIds.newRandom();
                    ScopedValue.where(SCOPED_PATTERN_PUBLICID_FOR_NID, EntityBinding.Concept.pattern())
                            .call(() -> PrimitiveData.nid(publicId));
                }

                // Create the stamp first
                stampEntity = composer.createStamp(state != null ? state : composer.getDefaultState(), null);

                // Create empty version list builder
                RecordListBuilder<ConceptVersionRecord> versionRecords = RecordListBuilder.make();

                // Create the concept record using the new makeNew method (in-memory)
                this.conceptRecord = ConceptRecord.makeNew(publicId, versionRecords);

                // Add the initial empty version for the current stamp
                ConceptVersionRecord versionRecord = new ConceptVersionRecord(this.conceptRecord, stampEntity.nid());
                versionRecords.addAndBuild(versionRecord);

                // Wrap in observable without persisting yet
                observableConcept = ObservableEntity.packagePrivateGet(this.conceptRecord);

                // Create the editable version for the new stamp-backed version
                editableVersion = ObservableConceptVersion.Editable.getOrCreate(
                        observableConcept,
                        observableConcept.versions().getFirst(),
                        stampEntity,
                        composer.getOrCreateTransaction()
                );

                // Track for commit/rollback management
                composer.getTransaction().addComponent(stampEntity);
                composer.getTransaction().addComponent(observableConcept);
                composer.trackEditable(editableVersion);
                composer.trackNewComponent(observableConcept);
            }
        }
        /**
         * Sets the public ID for this concept (optional - will be generated if not provided).
         */
        public ObservableConceptBuilder publicId(PublicId publicId) {
            this.publicId = publicId;
            ScopedValue.where(SCOPED_PATTERN_PUBLICID_FOR_NID, EntityBinding.Concept.pattern())
                    .call(() -> PrimitiveData.nid(publicId));
            return this;
        }

        /**
         * Returns the editable version for UI binding.
         */
        public ObservableConceptVersion.Editable getEditableVersion() {
            ensureInitialized();
            return editableVersion;
        }

        /**
         * Returns the observable concept being built.
         */
        public ObservableConcept getObservableConcept() {
            ensureInitialized();
            return observableConcept;
        }

        /**
         * Returns the observable entity being composed (implements EntityComposer).
         */
        @Override
        public ObservableConcept getEntity() {
            return getObservableConcept();
        }

        /**
         * Checks if the editable version has unsaved changes.
         */
        @Override
        public boolean hasUnsavedChanges() {
            return editableVersion != null && editableVersion.hasUnsavedChanges();
        }

        @Override
        public ObservableConcept build() {
            // Implementation would create the concept entity
            throw new UnsupportedOperationException("Implementation pending");
        }

        @Override
        public void save() {
            ensureInitialized();
            // Persist the concept record and stage components in the transaction
            Entity.provider().putEntity(this.conceptRecord);
            if (editableVersion.hasUnsavedChanges()) {
                editableVersion.save();
            }
            composer.getTransaction().addComponent(stampEntity);
            composer.getTransaction().addComponent(observableConcept);
        }
    }

    /**
     * Builder for creating NEW semantic entities with fluent field configuration.
     * <p>     * Use this when you need to create a new semantic annotation on an existing entity.
     * Semantics attach meaning to entities through patterns with typed fields.
     *
     * <p><b>When to Use Builder vs Editor</b>
     * <ul>
     *   <li><b>Use Builder</b> - When creating a NEW semantic that doesn't exist yet</li>
     *   <li><b>Use Editor</b> - When modifying an EXISTING semantic you already have</li>
     * </ul>
     *
     * <p><b>Unified API</b>
     * Both Builder and Editor provide the same core methods for consistency:
     * <ul>
     *   <li>{@link #getEditableVersion()} - Access editable version for UI binding</li>
     *   <li>{@link #getEditableFields()} - Access editable fields for UI binding</li>
     *   <li>{@link #getObservableSemantic()} - Access the observable semantic (after save/build)</li>
     *   <li>{@link #save()} - Save changes as uncommitted</li>
     *   <li>{@link #hasUnsavedChanges()} - Check if there are unsaved changes</li>
     * </ul>
     *
     * <p><b>Example Usage</b>
     * <pre>{@code
     * // Create a description semantic on a concept
     * ObservableSemanticBuilder builder = composer.createSemanticBuilder(
     *     KernelPattern.DESCRIPTION_PATTERN,
     *     myConcept
     * );
     *
     * // Save to create the semantic entity
     * builder.save();
     *
     * // Access the semantic and set field values
     * ObservableSemantic semantic = builder.getSemantic();
     * ObservableList<ObservableField.Editable<?>> fields = builder.getEditableFields();
     *
     * // Bind fields to UI controls
     * ((ObservableField.Editable<String>) fields.get(0))
     *     .editableValueProperty()
     *     .bindBidirectional(textField.textProperty());
     *
     * // Or set values programmatically
     * ((ObservableField.Editable<String>) fields.get(0)).setValue("My description");
     * ((ObservableField.Editable<Object>) fields.get(1)).setValue(KernelConcept.ENGLISH_LANGUAGE);
     *
     * // Check for changes
     * if (builder.hasUnsavedChanges()) {
     *     builder.save();
     * }
     *
     * composer.commit();
     * }</pre>
     *
     * @see ObservableSemanticEditor for editing existing semantics
     */
    private final class ObservableSemanticBuilder extends EntityBuilder<ObservableSemantic>
            implements EntityComposer<ObservableSemanticVersion.Editable, ObservableSemantic> {
        private final Entity referencedComponent;
        private final PatternEntity pattern;
        private PublicId publicId;
        private final List<Object> fieldValues = new ArrayList<>();
        private ObservableSemanticVersion.Editable editableVersion;
        private ObservableSemantic observableSemantic;
        private SemanticRecord semanticRecord;
        private ObservableStamp stampEntity;
        /** The module its version is saved in: the composer's, unless composed with another. */
        private long module = ObservableComposer.this.moduleNid;

        private ObservableSemanticBuilder(ObservableComposer composer, long referencedComponentNid, long patternNid) {
            super(composer);
            this.referencedComponent = ObservableEntityHandle.get(referencedComponentNid).expectEntity();
            this.pattern = EntityHandle.get(patternNid).expectPattern();
        }

        private ObservableSemanticBuilder(ObservableComposer composer, ObservableEntity referencedComponent, long patternNid) {
            super(composer);
            this.referencedComponent = referencedComponent;
            this.pattern = EntityHandle.get(patternNid).expectPattern();
        }

        private void ensureInitialized() {
            if (observableSemantic == null) {
                // Generate publicId if not provided
                if (publicId == null) {
                    publicId = PublicIds.newRandom();
                    // Ensure we generate a nid using the Pattern's Pattern public ID.
                    // Required for the RocksDB approach
                    ScopedValue.where(SCOPED_PATTERN_PUBLICID_FOR_NID, this.pattern)
                            .call(() -> PrimitiveData.nid(publicId));
                }

                // Create the stamp first
                stampEntity = composer.createStamp(state != null ? state : composer.getDefaultState(), module, null);

                // Prepare versions list (in-memory)
                RecordListBuilder<SemanticVersionRecord> versions = RecordListBuilder.make();

                // Create a new semantic record in-memory
                this.semanticRecord = SemanticRecord.makeNew(publicId, pattern.nid(), referencedComponent.nid(), versions);

                // Always start with an empty version sized by the pattern (null fields allowed)
                makeEmptyVersion(this.semanticRecord, stampEntity, versions);

                versions.build();

                // Wrap in Observable without persisting yet
                observableSemantic = ObservableEntity.packagePrivateGet(this.semanticRecord);

                // Create editable version for current stamp
                editableVersion = observableSemantic.getVersion(this.stampEntity)
                        .orElseThrow(() -> new IllegalStateException("New semantic missing version for stamp nid " + this.stampEntity.nid()))
                        .getEditableVersion(this.stampEntity, composer.getOrCreateTransaction());

                // Track for commit/rollback management
                composer.getTransaction().addComponent(this.stampEntity);
                composer.getTransaction().addComponent(observableSemantic);
                composer.trackEditable(editableVersion);
                composer.trackNewComponent(observableSemantic);
            }
        }

        /**
         * The starting field values for a fresh semantic of the pattern: the pattern's
         * authored default value semantic when one resolves at the composer's view
         * position ({@code StampCalculator#getDefault} — computed identity, per-path
         * preference), offered whole and verbatim in declared order; otherwise — or when
         * the authored default's arity disagrees with the pattern's field definitions —
         * the per-datatype generated values.
         *
         * @param patternVersion the pattern version whose field definitions apply
         * @return one starting value per declared field
         */
        private Object[] initialFieldValues(ObservablePatternVersion patternVersion) {
            Latest<SemanticEntityVersion> authoredDefault = ObservableComposer.this.viewCalculator
                    .getDefault(PatternFacade.make(pattern.nid()));
            if (authoredDefault.isPresent()) {
                ImmutableList<Object> authoredValues = authoredDefault.get().fieldValues();
                if (authoredValues.size() == patternVersion.fieldDefinitions().size()) {
                    return authoredValues.toArray();
                }
                LOG.warn("Default value semantic of {} has {} field(s) but the pattern declares {}"
                                + " - falling back to generated defaults",
                        pattern.description(), authoredValues.size(),
                        patternVersion.fieldDefinitions().size());
            }
            return generateDefaultFieldValues(patternVersion).toArray();
        }

        private void makeEmptyVersion(SemanticRecord semanticRecord, ObservableStamp stampEntity, RecordListBuilder versions) {
            Latest<PatternEntityVersion> latestPattern = ObservableComposer.this.viewCalculator.latestPatternEntityVersion(this.pattern);
            latestPattern.ifPresentOrElse(version -> {
               int fieldCount = version.fieldDefinitions().size();
//               Object[] fieldValues = new Object[fieldCount];
                ObservablePattern observablePattern = ObservableEntityHandle.get(pattern.nid()).expectPattern();
                ObservablePatternSnapshot observablePatternSnapshot = observablePattern.getSnapshot(viewCalculator);
                ObservablePatternVersion observablePatternVersion = observablePatternSnapshot.getLatestVersion().get();
                Object[] fieldValues = initialFieldValues(observablePatternVersion);
               // Fields are NOT initialized as null - applications DO NOT NEED TO set all field values before saving
               // Attempting to save with null fields will throw IllegalArgumentException
               SemanticVersion semanticVersion = new SemanticVersionRecord(semanticRecord, stampEntity.nid(), Lists.immutable.of(fieldValues));
               versions.add(semanticVersion);
            }, () -> {
                String errorString = "Pattern latest version not found: \n" +
                        this.pattern + " \n\n For coordinate: " + viewCalculator.stampCoordinate() + "\n\n";
                LOG.error(errorString);
                throw new IllegalStateException(errorString);
            });
        }

        /**
         * Sets the public ID for this semantic (optional).
         */
        public ObservableSemanticBuilder publicId(PublicId publicId) {
            this.publicId = publicId;
            // Ensure we generate a nid using the Pattern's Pattern public ID.
            // Required for the RocksDB approach
            ScopedValue.where(SCOPED_PATTERN_PUBLICID_FOR_NID, pattern)
                    .call(() -> PrimitiveData.nid(publicId));

            return this;
        }

        /**
         * Sets a field value by index.
         */
        public ObservableSemanticBuilder setFieldValue(int index, Object value) {
            while (fieldValues.size() <= index) {
                fieldValues.add(null);
            }
            fieldValues.set(index, value);
            return this;
        }

        /**
         * Returns the editable version for UI binding.
         */
        public ObservableSemanticVersion.Editable getEditableVersion() {
            ensureInitialized();
            return editableVersion;
        }

        /**
         * Returns the editable fields for UI binding.
         */
        public ObservableList<ObservableField.Editable<?>> getEditableFields() {
            ensureInitialized();
            return editableVersion.getEditableFields();
        }

        /**
         * Returns the observable semantic being built.
         */
        public ObservableSemantic getObservableSemantic() {
            ensureInitialized();
            return observableSemantic;
        }

        /**
         * Returns the observable entity being composed (implements EntityComposer).
         */
        @Override
        public ObservableSemantic getEntity() {
            return getObservableSemantic();
        }

        /**
         * Checks if the editable version has unsaved changes.
         */
        @Override
        public boolean hasUnsavedChanges() {
            return editableVersion != null && editableVersion.hasUnsavedChanges();
        }

        @Override
        public ObservableSemantic build() {
            throw new UnsupportedOperationException("Implementation pending");
        }

        @Override
        public void save() {
            ensureInitialized();
            // Persist the semantic record; versions may have null fields until authored
            Entity.provider().putEntity(this.semanticRecord);
            if (editableVersion.hasUnsavedChanges()) {
                editableVersion.save();
            }
            // Components already added to transaction during initialization
        }
    }

    /**
     * Builder for creating new pattern entities.
     */
    private final class ObservablePatternBuilder extends EntityBuilder<ObservablePattern>
            implements EntityComposer<ObservablePatternVersion.Editable, ObservablePattern> {
        private PublicId publicId;
        private ObservablePatternVersion.Editable editableVersion; // Strong reference to ensure it's not GC'd
        private ObservablePattern observablePattern; // Strong reference to avoid GC
        private PatternRecord patternRecord;
        private ObservableStamp stampEntity;

        private ObservablePatternBuilder(ObservableComposer composer) {
            super(composer);
        }

        /**
         * Sets the public ID for this pattern (optional).
         */
        public ObservablePatternBuilder publicId(PublicId publicId) {
            this.publicId = publicId;
            // Diagnostic for ikmdev/komet-desktop#12: confirm this code path runs on UI "Publish" of a new pattern.
            LOG.info("ObservablePatternBuilder.publicId: allocating nid for publicId={} (scopedPatternPublicId={})",
                    publicId, EntityBinding.Pattern.pattern().publicId());
            ScopedValue.where(SCOPED_PATTERN_PUBLICID_FOR_NID, EntityBinding.Pattern.pattern())
                    .call(() -> PrimitiveData.nid(publicId));
            return this;
        }

        /**
         * Returns the editable version for UI binding.
         */
        public ObservablePatternVersion.Editable getEditableVersion() {
            ensureInitialized();
            return editableVersion;
        }

        private void ensureInitialized() {
            if (observablePattern == null) {
                // Generate publicId if not provided
                if (publicId == null) {
                    publicId = PublicIds.newRandom();
                    // Diagnostic for ikmdev/komet-desktop#12: confirm this code path runs on UI "Publish" of a new pattern.
                    LOG.info("PatternComposer.ensureInitialized: allocating nid for new pattern publicId={} (scopedPatternPublicId={})",
                            publicId, EntityBinding.Pattern.pattern().publicId());
                    ScopedValue.where(SCOPED_PATTERN_PUBLICID_FOR_NID, EntityBinding.Pattern.pattern())
                            .call(() -> PrimitiveData.nid(publicId));
                }

                // Create the stamp first (in-memory)
                stampEntity = composer.createStamp(state != null ? state : composer.getDefaultState(), null);

                // Prepare versions list (in-memory)
                RecordListBuilder versions = RecordListBuilder.make();

                // Create a Pattern entity in-memory and keep reference
                this.patternRecord = PatternRecord.makeNew(publicId, versions);

                // Wrap in Observable without persisting yet
                observablePattern = ObservableEntity.packagePrivateGet(this.patternRecord);

                // Create the editable version
                if (observablePattern.versions().isEmpty()) {
                    makeEmptyVersion(patternRecord, stampEntity, versions);
                } else {
                    // Is there a version matching the stamp already? If so, we are done.
                    if (!observablePattern.getVersion(stampEntity.nid()).isPresent()) {
                        // No match, so we need to create a new one and will populate it with the latest version
                        ObservableComposer.this.viewCalculator.latestPatternEntityVersion(observablePattern).ifPresentOrElse(version -> {
                            int definitionCount = version.fieldDefinitions().size();
                            FieldDefinitionRecord[] definitions = new FieldDefinitionRecord[definitionCount];
                            for (int i = 0; i < definitionCount; i++) {
                                definitions[i] = (FieldDefinitionRecord) version.fieldDefinitions().get(i);
                            }
                            PatternVersionRecord semanticVersion = new PatternVersionRecord(patternRecord, stampEntity.nid(),
                                    version.semanticPurposeNid(), version.semanticMeaningNid(), Lists.immutable.of(definitions));
                            versions.add(semanticVersion);
                            observablePattern.versions().forEach(v ->
                                    versions.add(v.getVersionRecord().withChronology(patternRecord)));
                        }, () -> {
                            // no latest, so create an empty one.
                            makeEmptyVersion(patternRecord, stampEntity, versions);
                            observablePattern.versions().forEach(v ->
                                    versions.add(v.getVersionRecord().withChronology(patternRecord)));
                        });
                    }
                }
                // Update the observable pattern
                observablePattern = ObservableEntity.packagePrivateGet(patternRecord);
                editableVersion = observablePattern.getVersion(stampEntity).get().getEditableVersion(stampEntity, composer.getOrCreateTransaction());
                composer.getTransaction().addComponent(stampEntity);
                composer.getTransaction().addComponent(observablePattern);
                composer.trackEditable(editableVersion);
                composer.trackNewComponent(observablePattern);
            }
        }

        private void makeEmptyVersion(PatternRecord patternRecord, ObservableStamp stampEntity, RecordListBuilder versions) {
            PatternVersionRecord patternVersionRecord = new PatternVersionRecord(patternRecord, stampEntity.nid(),
            KometConcept.PURPOSE.nid(), KometConcept.MEANING.nid(),
                    Lists.immutable.empty());
            versions.add(patternVersionRecord);
        }

        /**
         * Returns the observable pattern being built.
         */
        public ObservablePattern getObservablePattern() {
            ensureInitialized();
            return observablePattern;
        }

        /**
         * Returns the observable entity being composed (implements EntityComposer).
         */
        @Override
        public ObservablePattern getEntity() {
            return getObservablePattern();
        }

        /**
         * Checks if the editable version has unsaved changes.
         */
        @Override
        public boolean hasUnsavedChanges() {
            return editableVersion != null && editableVersion.hasUnsavedChanges();
        }

        @Override
        public ObservablePattern build() {
            throw new UnsupportedOperationException("Implementation pending");
        }

        @Override
        public void save() {
            ensureInitialized();
            // Persist the pattern record; definitions may be incomplete until authored
            Entity.provider().putEntity(this.patternRecord);
            if (editableVersion.hasUnsavedChanges()) {
                editableVersion.save();
            }
            // Components already added to transaction during initialization
        }
    }

    /**
     * The version an editor starts from: the latest version under this composer's view, as the
     * stamp calculator finds it. Not {@code versions().getLast()}: the versions are in the hash
     * order of their stamp nids, which changed when nids widened to {@code long}, so the last of
     * them is not the latest. When the calculator finds no latest version, as for an entity whose
     * only versions are outside the view, the last version is used, as before.
     */
    <OV extends ObservableEntityVersion<?, ?>> OV versionToEdit(ObservableEntity<OV> entity) {
        Latest<EntityVersion> latest = viewCalculator.latest(entity.nid());
        if (latest.isPresent()) {
            long stampNid = latest.get().stampNid();
            for (OV version : entity.versions()) {
                if (version.stampNid() == stampNid) {
                    return version;
                }
            }
        }
        return entity.versions().getLast();
    }

    /**
     * Whether an edit of the entity in the given state changes its state: the version an editor
     * starts from ({@link #versionToEdit}) is in another. An editor saves such an edit even when
     * no field changed, which is how a component is retired.
     */
    <OV extends ObservableEntityVersion<?, ?>> boolean changesState(ObservableEntity<OV> entity, State state) {
        return versionToEdit(entity).getVersionRecord().state() != state;
    }

    /**
     * Editor for modifying EXISTING concept entities.
     * <p>     * Use this when you need to edit a concept that already exists in the database.
     * The editor creates a new editable version with the composer's STAMP coordinates,
     * allowing you to modify the entity while tracking changes.
     *
     * <p><b>When to Use Editor vs Builder</b>
     * <ul>
     *   <li><b>Use Builder</b> - When creating a NEW entity that doesn't exist yet</li>
     *   <li><b>Use Editor</b> - When modifying an EXISTING entity you already have</li>
     * </ul>
     *
     * <p><b>Unified API</b>
     * Both Builder and Editor provide the same core methods for consistency:
     * <ul>
     *   <li>{@link #getEditableVersion()} - Access editable version for UI binding</li>
     *   <li>{@link #getConcept()} - Access the observable concept being edited</li>
     *   <li>{@link #save()} - Save changes as uncommitted</li>
     *   <li>{@link #hasUnsavedChanges()} - Check if there are unsaved changes</li>
     * </ul>
     *
     * <p><b>Example Usage</b>
     * <pre>{@code
     * // Get an existing concept
     * ObservableConcept concept = ObservableEntityHandle.getConceptOrThrow(conceptNid);
     *
     * // Create composer and start editing
     * ObservableComposer composer = ObservableComposer.builder()
     *     .author(KernelConcept.USER)
     *     .module(KernelConcept.PRIMORDIAL_MODULE)
     *     .path(KernelConcept.DEVELOPMENT_PATH)
     *     .build();
     *
     * ObservableConceptEditor editor = composer.editConcept(concept);
     *
     * // Get the editable version and modify it
     * ObservableConceptVersion.Editable editable = editor.getEditableVersion();
     * editable.editableStateProperty().set(State.INACTIVE);
     *
     * // Check for changes before saving
     * if (editor.hasUnsavedChanges()) {
     *     editor.save();
     * }
     *
     * // Commit when ready
     * composer.commit();
     * }</pre>
     *
     * @see ObservableConceptBuilder for creating new concepts
     */
    private static final class ObservableConceptEditor
            implements EntityComposer<ObservableConceptVersion.Editable, ObservableConcept> {
        private final ObservableComposer composer;
        private final ObservableConcept concept;
        private ObservableConceptVersion.Editable editableVersion;

        private ObservableConceptEditor(ObservableComposer composer, ObservableConcept concept) {
            this.composer = composer;
            this.concept = concept;
        }

        /**
         * Returns the editable version for UI binding.
         */
        public ObservableConceptVersion.Editable getEditableVersion() {
            if (editableVersion == null) {
                // Create editable version with composer's stamp
                ObservableStamp stamp = composer.createStamp(composer.getDefaultState(), concept.entity());
                ObservableConceptVersion latestVersion = composer.versionToEdit(concept);
                editableVersion = latestVersion.getEditableVersion(stamp, composer.getOrCreateTransaction());
                composer.trackEditable(editableVersion);
            }
            return editableVersion;
        }

        /**
         * Saves changes as uncommitted: changed fields, or the composer's state when it is not the
         * state of the version edited, so a composer of state {@code INACTIVE} retires the component.
         */
        @Override
        public void save() {
            // A state-only edit, a retirement, saves without its editable version having been opened.
            if (editableVersion == null && composer.changesState(concept, composer.getDefaultState())) {
                getEditableVersion();
            }
            if (editableVersion != null) {
                editableVersion.save();
            }
        }

        /**
         * Returns the observable concept being edited.
         */
        public ObservableConcept getConcept() {
            return concept;
        }

        /**
         * Returns the observable entity being composed (implements EntityComposer).
         */
        @Override
        public ObservableConcept getEntity() {
            return concept;
        }

        /**
         * Checks if there are unsaved changes: changed fields, or a change of state that {@link #save()} would save.
         */
        @Override
        public boolean hasUnsavedChanges() {
            return editableVersion == null
                    ? composer.changesState(concept, composer.getDefaultState())
                    : editableVersion.hasUnsavedChanges() || editableVersion.changesState();
        }
    }

    /**
     * Editor for modifying EXISTING semantic entities.
     * <p>     * Use this when you need to edit a semantic that already exists in the database.
     * The editor creates a new editable version with the composer's STAMP coordinates,
     * providing access to editable fields for UI binding and modification.
     *
     * <p><b>When to Use Editor vs Builder</b>
     * <ul>
     *   <li><b>Use Builder</b> - When creating a NEW semantic that doesn't exist yet</li>
     *   <li><b>Use Editor</b> - When modifying an EXISTING semantic you already have</li>
     * </ul>
     *
     * <p><b>Unified API</b>
     * Both Builder and Editor provide the same core methods for consistency:
     * <ul>
     *   <li>{@link #getEditableVersion()} - Access editable version for UI binding</li>
     *   <li>{@link #getEditableFields()} - Access editable fields for UI binding</li>
     *   <li>{@link #getSemantic()} - Access the observable semantic being edited</li>
     *   <li>{@link #save()} - Save changes as uncommitted</li>
     *   <li>{@link #hasUnsavedChanges()} - Check if there are unsaved changes</li>
     * </ul>
     *
     * <p><b>Example Usage</b>
     * <pre>{@code
     * // Get an existing semantic (e.g., a description)
     * ObservableSemantic semantic = ObservableEntityHandle.getSemanticOrThrow(semanticNid);
     *
     * // Create composer and start editing
     * ObservableComposer composer = ObservableComposer.builder()
     *     .author(KernelConcept.USER)
     *     .module(KernelConcept.PRIMORDIAL_MODULE)
     *     .path(KernelConcept.DEVELOPMENT_PATH)
     *     .build();
     *
     * ObservableSemanticEditor editor = composer.editSemantic(semantic);
     *
     * // Get editable fields and modify them
     * ObservableList<ObservableField.Editable<?>> fields = editor.getEditableFields();
     * ObservableField.Editable<String> textField = (ObservableField.Editable<String>) fields.get(0);
     *
     * // Bind to UI control
     * myTextField.textProperty().bindBidirectional(textField.editableValueProperty());
     *
     * // Or modify directly
     * textField.setValue("Updated description text");
     *
     * // Check for changes and save
     * if (editor.hasUnsavedChanges()) {
     *     editor.save();
     * }
     *
     * // Commit the transaction
     * composer.commit();
     * }</pre>
     *
     * @see ObservableSemanticBuilder for creating new semantics
     */
    private static final class ObservableSemanticEditor
            implements EntityComposer<ObservableSemanticVersion.Editable, ObservableSemantic> {
        private final ObservableComposer composer;
        private final ObservableSemantic semantic;
        /** The state its version is saved in: the composer's default, unless composed with another. */
        private final State state;
        /** The module its version is saved in: the composer's, unless composed with another. */
        private final long module;
        private ObservableSemanticVersion.Editable editableVersion;

        private ObservableSemanticEditor(ObservableComposer composer, ObservableSemantic semantic, State state) {
            this(composer, semantic, state, composer.getModuleNid());
        }

        private ObservableSemanticEditor(ObservableComposer composer, ObservableSemantic semantic, State state, long module) {
            this.composer = composer;
            this.semantic = semantic;
            this.state = state;
            this.module = module;
        }

        /**
         * Returns the editable version for UI binding.
         */
        public ObservableSemanticVersion.Editable getEditableVersion() {
            if (editableVersion == null) {
                ObservableStamp stamp = composer.createStamp(state, module, semantic.entity());

//                ObservableStamp stamp;
//                if (semantic.uncommitted() && semantic.versions().size() == 1) {
//                    stamp = new ObservableStamp(semantic.versions().get(0).stamp());
//                } else {
//                    stamp = composer.createStamp(composer.getDefaultState(), semantic.entity());
//                }
                if (semantic.versions().isEmpty()) {

                }
                LOG.info("### SEMANTIC VERSION LIST: {}", semantic.versions());
                ObservableSemanticVersion latestVersion = composer.versionToEdit(semantic);
                editableVersion = latestVersion.getEditableVersion(stamp, composer.getOrCreateTransaction());
                composer.trackEditable(editableVersion);
            }
            return editableVersion;
        }

        /**
         * Returns the editable fields for UI binding.
         */
        public ObservableList<ObservableField.Editable<?>> getEditableFields() {
            return getEditableVersion().getEditableFields();
        }

        /**
         * Saves changes as uncommitted: changed fields, or the composer's state when it is not the
         * state of the version edited, so a composer of state {@code INACTIVE} retires the component.
         */
        @Override
        public void save() {
            // A state-only edit, a retirement, saves without its editable version having been opened.
            if (editableVersion == null && composer.changesState(semantic, state)) {
                getEditableVersion();
            }
            if (editableVersion != null) {
                editableVersion.save();
            }
        }

        /**
         * Returns the observable semantic being edited.
         */
        public ObservableSemantic getSemantic() {
            return semantic;
        }

        /**
         * Returns the observable entity being composed (implements EntityComposer).
         */
        @Override
        public ObservableSemantic getEntity() {
            return semantic;
        }

        /**
         * Checks if there are unsaved changes: changed fields, or a change of state that {@link #save()} would save.
         */
        @Override
        public boolean hasUnsavedChanges() {
            return editableVersion == null
                    ? composer.changesState(semantic, state)
                    : editableVersion.hasUnsavedChanges() || editableVersion.changesState();
        }
    }

    /**
     * Editor for existing pattern entities.
     */
    private static final class ObservablePatternEditor
            implements EntityComposer<ObservablePatternVersion.Editable, ObservablePattern> {
        private final ObservableComposer composer;
        private final ObservablePattern pattern;
        private ObservablePatternVersion.Editable editableVersion;

        private ObservablePatternEditor(ObservableComposer composer, ObservablePattern pattern) {
            this.composer = composer;
            this.pattern = pattern;
        }

        /**
         * Returns the editable version for UI binding.
         */
        public ObservablePatternVersion.Editable getEditableVersion() {
            if (editableVersion == null) {
                ObservableStamp stamp = composer.createStamp(composer.getDefaultState(), pattern.entity());
                ObservablePatternVersion latestVersion = composer.versionToEdit(pattern);
                editableVersion = latestVersion.getEditableVersion(stamp, composer.getOrCreateTransaction());
                composer.trackEditable(editableVersion);
            }
            return editableVersion;
        }

        /**
         * Saves changes as uncommitted: changed fields, or the composer's state when it is not the
         * state of the version edited, so a composer of state {@code INACTIVE} retires the component.
         */
        @Override
        public void save() {
            // A state-only edit, a retirement, saves without its editable version having been opened.
            if (editableVersion == null && composer.changesState(pattern, composer.getDefaultState())) {
                getEditableVersion();
            }
            if (editableVersion != null) {
                editableVersion.save();
            }
        }

        /**
         * Returns the observable pattern being edited.
         */
        public ObservablePattern getPattern() {
            return pattern;
        }

        /**
         * Returns the observable entity being composed (implements EntityComposer).
         */
        @Override
        public ObservablePattern getEntity() {
            return pattern;
        }

        /**
         * Checks if there are unsaved changes: changed fields, or a change of state that {@link #save()} would save.
         */
        @Override
        public boolean hasUnsavedChanges() {
            return editableVersion == null
                    ? composer.changesState(pattern, composer.getDefaultState())
                    : editableVersion.hasUnsavedChanges() || editableVersion.changesState();
        }
    }
}