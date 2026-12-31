package dev.ikm.komet.framework.observable;

import dev.ikm.tinkar.common.util.SetOnce;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import dev.ikm.tinkar.entity.*;
import dev.ikm.tinkar.entity.transaction.Transaction;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.EntityBinding;
import dev.ikm.tinkar.terms.State;
import javafx.beans.property.*;
import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.list.MutableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;


/**
 * Generic abstract base for type-safe observable version implementations.
 * <p>Provides the generic type parameters and shared implementation for all observable
 * entity version types. This is Layer 2 of the Marker-Generic-Concrete pattern,
 * sitting between the simple {@link ObservableVersion} marker interface and
 * concrete final implementations like {@link ObservableConceptVersion}.
 *
 * <h2>Pattern Structure</h2>
 * <ul>
 *   <li><b>Layer 1 (Marker):</b> {@link ObservableVersion} - Generic-free consumer API</li>
 *   <li><b>Layer 2 (Generic):</b> {@code ObservableEntityVersion<OE, V>} - Type-safe inheritance (this class)</li>
 *   <li><b>Layer 3 (Concrete):</b> {@link ObservableConceptVersion}, etc. - Full type reification</li>
 * </ul>
 *
 * <h2>Symmetry with Entity Hierarchy</h2>
 * <p>This class mirrors {@link ObservableEntity} in structure and purpose:
 * <pre>
 * {@code ObservableEntity<OV>}              ←→  {@code ObservableEntityVersion<OE, V>}
 * ├─ Generic type parameters             ├─ Generic type parameters
 * ├─ Shared version management           ├─ Shared field management
 * └─ Abstract wrap() method              └─ Abstract methods for subclasses
 * </pre>
 *
 * @param <OE> the observable entity type (e.g., {@link ObservableConcept})
 * @param <V> the entity version record type (e.g., {@link ConceptVersionRecord})
 */
public abstract sealed class ObservableEntityVersion<OE extends ObservableChronology, V extends EntityVersion>
        implements EntityVersion, ObservableComponent, ObservableVersion
        permits ObservableConceptVersion, ObservablePatternVersion,
                ObservableSemanticVersion, ObservableStampVersion {

    protected final ReadOnlyObjectWrapper<EntityVersion> versionProperty = new ReadOnlyObjectWrapper<>();

    private final ReadOnlyObjectWrapper<State> stateProperty = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyLongWrapper timeProperty = new ReadOnlyLongWrapper();
    private final ReadOnlyObjectWrapper<ConceptFacade> authorProperty = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyObjectWrapper<ConceptFacade> moduleProperty = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyObjectWrapper<ConceptFacade> pathProperty = new ReadOnlyObjectWrapper<>();

    private final Supplier<ReadOnlyProperty<Feature<ObservableVersion>>> featurePropertySupplier =
            SetOnce.supplier(() -> new ReadOnlyObjectWrapper<>(this.getObservableEntity(),
                    this.getClass().getSimpleName(),
                    (Feature<ObservableVersion>) this).getReadOnlyProperty());


    private final OE observableEntity;

    ObservableEntityVersion(OE observableEntity, V entityVersion) {
        this.observableEntity = observableEntity;
        setVersionInternal(entityVersion);
    }

    /**
     * Package-private method to update version data. Only called from updateVersions() flow.
     */
    void setVersionInternal(EntityVersion entityVersion) {
        versionProperty.set(entityVersion);
        stateProperty.set(entityVersion.state());
        timeProperty.set(entityVersion.time());
        authorProperty.set(EntityHandle.get(entityVersion.authorNid()).expectConcept("Getting author nid: "));
        moduleProperty.set(EntityHandle.get(entityVersion.moduleNid()).expectConcept("Getting module nid: " + entityVersion.moduleNid() + " "));
        pathProperty.set(EntityHandle.get(entityVersion.pathNid()).expectConcept("Getting path nid: "));
    }

    /**
     * Returns the observable entity (chronology) containing this version.
     * <p>     * Implements the marker interface method with concrete return type.
     */
    @Override
    public final OE getObservableEntity() {
        return observableEntity;
    }
    // TODO: replace with JEP 502: Stable Values when finalized, or for testing.
    AtomicInteger versionIndex = new AtomicInteger(-1);

    @Override
    public FeatureKey featureKey() {
        return FeatureKey.Entity.Version(nid(), stampNid());
    }

    @Override
    public ObservableComponent containingComponent() {
        return getObservableEntity();
    }

    public long nid() {
        return versionProperty.get().nid();
    }

    public V version() {
        return (V) versionProperty.getValue();
    }

    public ReadOnlyObjectProperty<? extends EntityVersion> versionProperty() {
        return versionProperty.getReadOnlyProperty();
    }

    @Override
    public Entity entity() {
        return version().entity();
    }

    @Override
    public long stampNid() {
        return version().stampNid();
    }

    @Override
    public Entity chronology() {
        return version().chronology();
    }

    public ReadOnlyObjectProperty<State> stateProperty() {
        return stateProperty.getReadOnlyProperty();
    }

    public ReadOnlyLongProperty timeProperty() {
        return timeProperty.getReadOnlyProperty();
    }

    public ReadOnlyObjectProperty<ConceptFacade> authorProperty() {
        return authorProperty.getReadOnlyProperty();
    }

    public ReadOnlyObjectProperty<ConceptFacade> moduleProperty() {
        return moduleProperty.getReadOnlyProperty();
    }

    public ReadOnlyObjectProperty<ConceptFacade> pathProperty() {
        return pathProperty.getReadOnlyProperty();
    }

    @Override
    public int hashCode() {
        return Objects.hash(getVersionRecord().stampNid());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o instanceof ObservableVersion observableVersion) {
            return getVersionRecord().equals(observableVersion.getVersionRecord());
        }
        return false;
    }

    public abstract V getVersionRecord();

    @Override
    public String toString() {
        return this.getClass().getSimpleName() + ": " + getVersionRecord().toString();
    }

    @Override
    public ReadOnlyProperty<? extends Feature<ObservableVersion>> featureProperty() {
        return this.featurePropertySupplier.get();
    }

    // TODO: replace with JEP 502: Stable Values when finalized to allow lazy initialization of feature.
    private AtomicReference<FeatureWrapper> versionStampReference = new AtomicReference<>();
    private FeatureWrapper getVersionStampFeature() {
        return versionStampReference.updateAndGet(currentValue -> currentValue != null
                ? currentValue
                : makeVersionStampFeature());
    }
    private FeatureWrapper makeVersionStampFeature() {
        FeatureKey locator = FeatureKey.Version.VersionStamp(this.nid(), this.stampNid());
        ObservableStamp stamp = ObservableEntityHandle.getStampOrThrow(stampNid());
        return new FeatureWrapper(stamp, EntityBinding.Stamp.Version.pattern().nid(),
                EntityBinding.Stamp.Version.stampFieldDefinitionIndex(),this, locator);
    }

    @Override
    public final ImmutableList<Feature<?>> getFeatures() {
        // TODO: replace with JEP 502: Stable Values when finalized to allow lazy initialization of feature lists.
        MutableList<Feature<?>> features = Lists.mutable.empty();
        addAdditionalVersionFeatures(features);

        if (this instanceof ObservableStampVersion) {
            // if this is an ObservableStampVersion, the fields will be added as part of addAdditionalVersionFeatures.
        } else {
            // Add the stamp features. Other layouts may choose to handle the stamp fields differently.
            // TODO: question if we should include the stamp fields here for convenience, or have the developer specifically retrieve them if wanted.
            ObservableStamp stamp = ObservableEntityHandle.getStampOrThrow(stampNid());
            ObservableStampVersion stampEntityVersion = stamp.lastVersion();
            stampEntityVersion.addAdditionalVersionFeatures( features);
        }
        // Add the feature for the stamp itself.
        features.add(getVersionStampFeature());

        return features.toImmutable();
    }

    protected abstract void addAdditionalVersionFeatures(MutableList<Feature<?>> features);

    public Feature<?> getFeature(FeatureKey.VersionFeature versionFeatureKey) {
        return getFeatures().select(feature -> versionFeatureKey.match(feature.featureKey())).getOnly();
    }

    //TODO: added temporarily to support intermediate state of KL merge with main.
    //TODO: Need to eliminate author for changes and make sure editing is performed correctly.
    private ConceptFacade authorForChanges;

    public void setAuthorForChanges(ConceptFacade authorForChanges){
        this.authorForChanges = authorForChanges;
    }
    public ConceptFacade getAuthorForChanges(){
        return this.authorForChanges;
    }

    /**
     * Returns the canonical editable version for this ObservableVersion with the specified stamp.
     * <p>     * The same stamp will always return the same editable version instance, allowing multiple
     * GUI components to bind to and edit the same working copy. Different stamps (e.g., for
     * different authors) will return different editable versions.
     * <p>     * Uses {@link ObservableStamp} instead of immutable StampEntity because the stamp can change
     * from uncommitted to committed state during the editing lifecycle.
     * <p>     * The editable version caches all field changes until either:
     * <ul>
     *   <li>{@link Editable#save()} - writes uncommitted version to database</li>
     *   <li>{@link Editable#commit()} - commits transaction and writes committed version</li>
     * </ul>
     *
     * @param editStamp the observable stamp to use for this editable version (typically identifies the author)
     * @param transaction the transaction to use for managing uncommitted changes
     * @return the canonical editable version for this stamp
     */
    public abstract EditableVersion getEditableVersion(ObservableStamp editStamp, Transaction transaction);

    /**
     * Base class for editable versions that cache field changes for GUI editing.
     * <p>     * Implements {@link EditableVersion} marker interface to provide clean API usage.
     *
     * @param <OE> the observable entity type
     * @param <OV> the observable version type
     * @param <V> the entity version record type
     */
    public abstract static sealed class Editable<OE extends ObservableEntity<?>,
            OV extends ObservableEntityVersion, V extends EntityVersion>
            implements EditableVersion  // ← Only implement EditableVersion

            permits ObservableConceptVersion.Editable, ObservablePatternVersion.Editable,
            ObservableSemanticVersion.Editable, ObservableStampVersion.Editable {

        private static final Logger LOG = LoggerFactory.getLogger(Editable.class);

        protected final OE observableEntity;
        protected final OV observableVersion;
        /** The stamp edits are saved under; moves with the transaction (see {@link #continueIn}). */
        protected ObservableStamp editStamp;
        protected V workingVersion;
        /** The transaction edits are saved in; replaced when it ends elsewhere (see {@link #save()}). */
        private Transaction transaction;
        /** The version this editable saved last, or {@code null} before its first save. */
        private V saved;

        /**
         * Package-private constructor. Use ObservableVersion.getEditableVersion(stamp) to create instances.
         */
        Editable(OE observableEntity, OV observableVersion, ObservableStamp editStamp, Transaction transaction) {
            this.observableEntity = Objects.requireNonNull(observableEntity, "Observable entity cannot be null");;
            this.observableVersion = Objects.requireNonNull(observableVersion, "Observable version cannot be null");
            this.editStamp = Objects.requireNonNull(editStamp, "Observable stamp cannot be null");
            this.workingVersion = (V) observableVersion.getVersionRecord();
            this.transaction = Objects.requireNonNull(transaction, "Transaction cannot be null"); // Set from constructor
        }

        /**
         * Returns the original ObservableVersion being edited.
         * <p>         * Implements {@link EditableVersion#getObservableVersion()}.
         */
        @Override
        public OV getObservableVersion() {
            return observableVersion;
        }

        /**
         * Returns the observable edit stamp for this editable version.
         * <p>         * Implements {@link EditableVersion#getEditStamp()}
         */
        @Override
        public ObservableStamp getEditStamp() {
            return editStamp;
        }

        /**
         * Returns the current working version with all cached changes.
         * <p>         * This is the version that will be saved/committed.
         */
        public V getWorkingVersion() {
            return workingVersion;
        }

        /**
         * Returns whether this editable version has unsaved changes.
         * <p>         * Implements {@link EditableVersion#hasUnsavedChanges()}.
         */
        @Override
        public boolean hasUnsavedChanges() {
            boolean hasChanges = !workingVersion.equals(observableVersion.getVersionRecord());
            LOG.debug("hasUnsavedChanges() called: {}", hasChanges);
            LOG.debug("  workingVersion: {}", workingVersion);
            LOG.debug("  observableVersion.getVersionRecord(): {}", observableVersion.getVersionRecord());
            if (workingVersion instanceof SemanticVersionRecord semanticWorking) {
                LOG.debug("  workingVersion.fieldValues(): {}", semanticWorking.fieldValues());
            }
            if (observableVersion.getVersionRecord() instanceof SemanticVersionRecord semanticObservable) {
                LOG.debug("  observableVersion.fieldValues(): {}", semanticObservable.fieldValues());
            }
            return hasChanges;
        }

        /**
         * Whether saving changes the component's state: the edit stamp's state is not the state of
         * the working version. A composer whose state is {@link dev.ikm.tinkar.terms.State#INACTIVE}
         * retires a component this way, with no field changed. Not an unsaved change in the sense of
         * {@link #hasUnsavedChanges()}, so a version merely opened for editing under a stamp of
         * another state is not saved by a commit; an explicit {@link #save()} saves it.
         *
         * @return true when the working version's state differs from the edit stamp's
         */
        public boolean changesState() {
            return workingVersion.state() != editStamp.lastVersion().state();
        }

        /**
         * Saves the current working version as an uncommitted version to the database: when a field
         * changed ({@link #hasUnsavedChanges()}), or when only its state does ({@link #changesState()}).
         * <p>         * Implements {@link EditableVersion#save()}.
         */
        @Override
        public void save() {
            LOG.debug("save() called");
            if (!hasUnsavedChanges() && !changesState()) {
                LOG.debug("save(): No unsaved changes, returning early");
                return;
            }
            LOG.debug("save(): Has unsaved changes, proceeding with save");
            if (workingVersion == saved && replacedByAnotherSave()) {
                // Unchanged since another save in the transaction replaced it: the edit lives on there.
                return;
            }

            if (!transaction.isOpen()) {
                Transaction continuation = transaction.continuation();
                if (continuation.isOpen()) {
                    // Its work was moved into another transaction (IKE-Network/ike-issues#1326): go on there.
                    continueIn(continuation);
                } else {
                    // The transaction this editable was opened in ended elsewhere (published or discarded
                    // from the journal's unpublished-changes panel). A stamp minted into an ended
                    // transaction would never commit, so this edit is saved in a transaction of its own.
                    transaction = Transaction.make();
                }
            }

            // Create uncommitted stamp if needed
            // Get or create uncommitted stamp
            StampEntity uncommittedStamp = transaction.getStampForEntities(
                    editStamp.lastVersion().state(),
                    editStamp.lastVersion().authorNid(),
                    editStamp.lastVersion().moduleNid(),
                    editStamp.lastVersion().pathNid(),
                    observableVersion.entity()
            );

            // Create new version with uncommitted stamp
            V newVersion = createVersionWithStamp(workingVersion, uncommittedStamp.nid());
            Entity<?> analogue = createAnalogue(newVersion);
            StampEntity<?> replacedStamp = pendingStampReplacedBy(uncommittedStamp);

            // Save to database - this will trigger update back to observable entity
            V oldVersion = (V) observableVersion.getVersionRecord();
            try {
                // Diagnostic for ikmdev/komet-desktop#12: decode the entity's nid so the (patternSeq, elementSeq) is obvious in the log.
                long analogueNid = analogue.nid();
                LOG.debug("save(): entity nid={} -> patternSeq={}, elementSeq={} (entityClass={})",
                        analogueNid,
                        dev.ikm.tinkar.common.id.impl.NidLayout.active().decodePatternSequence(analogueNid),
                        dev.ikm.tinkar.common.id.impl.NidLayout.active().decodeElementSequence(analogueNid),
                        analogue.getClass().getSimpleName());
                LOG.debug("save(): Saving uncommitted version to database: entity: \n{}" +
                        "\n\n new version: {}, \n\n old version: {}", analogue, newVersion, oldVersion);
                if (replacedStamp == null) {
                    observableEntity.saveToDB(analogue, newVersion, oldVersion);
                } else {
                    observableEntity.saveToDBReplacing(analogue, newVersion, oldVersion, replacedStamp.nid());
                }
            } catch (Exception e) {
                LOG.error("Error saving uncommitted version to database: ", e);
                throw new RuntimeException(e);
            }

            // Update working version
            workingVersion = newVersion;
            saved = newVersion;
        }

        /**
         * Whether the version this editable saved left the entity because another save in its
         * transaction replaced it ({@link #pendingStampReplacedBy}): writing it again, at a save or a
         * commit, would undo that save.
         */
        private boolean replacedByAnotherSave() {
            if (saved == null) {
                return false;
            }
            for (EntityVersion version : EntityHandle.get(observableVersion.nid()).expectEntity().versions()) {
                if (version.stampNid() == saved.stampNid()) {
                    return false;
                }
            }
            return true;
        }

        /**
         * The stamp of the entity's other pending version in this editable's transaction under the
         * same author, module and path as the stamp saved to, or {@code null} when it holds none
         * (IKE-Network/ike-issues#1326). Such a version is in another state: a description the
         * assistant retired, edited in a window that joined its change. A transaction holds one
         * pending version of a component per author, module and path, so the save replaces it;
         * left beside the save, both would commit at one time.
         *
         * @param saveStamp the uncommitted stamp the edit is saved under
         * @return the stamp whose version the save withdraws, or {@code null}
         */
        private StampEntity<?> pendingStampReplacedBy(StampEntity<?> saveStamp) {
            if (!(EntityHandle.get(observableVersion.nid()).orNull() instanceof Entity<?> stored)) {
                // A new component whose first write is this save: nothing of it is pending.
                return null;
            }
            for (EntityVersion version : stored.versions()) {
                StampEntity<?> stamp = version.stamp();
                if (version.uncommitted()
                        && stamp.nid() != saveStamp.nid()
                        && stamp.authorNid() == saveStamp.authorNid()
                        && stamp.moduleNid() == saveStamp.moduleNid()
                        && stamp.pathNid() == saveStamp.pathNid()
                        && Transaction.forStamp(stamp.publicId()).filter(owner -> owner == transaction).isPresent()) {
                    return stamp;
                }
            }
            return null;
        }

        /**
         * Commits the transaction and writes the committed version to the database.
         * <p>         * Implements {@link EditableVersion#commit()}.
         */
        @Override
        public void commit() {
            if (!transaction.isOpen() && transaction.continuation().isOpen()) {
                continueIn(transaction.continuation());
            }
            boolean replaced = workingVersion == saved && replacedByAnotherSave();
            transaction.commit();
            if (replaced) {
                return;     // the version replacing this one's was committed with the transaction
            }

            // After commit, create committed version
            StampEntity committedStamp = Entity.getStamp(editStamp.nid());
            V committedVersion = createVersionWithStamp(workingVersion, committedStamp.nid());
            Entity<?> analogue = createAnalogue(committedVersion);

            // Save committed version
            V oldVersion = workingVersion;
            observableEntity.saveToDB(analogue, committedVersion, oldVersion);

            workingVersion = committedVersion;
        }

        /**
         * Goes on in the transaction this editable's work was moved into
         * ({@link Transaction#moveInto}, IKE-Network/ike-issues#1326): the edit stamp becomes that
         * transaction's stamp of the same state, author, module and path, which holds the moved
         * version, and a working version saved under the old stamp is the moved version. The
         * canonical editable of the entity and the new stamp is this one.
         *
         * @param receiver the open transaction holding this editable's moved work
         */
        void continueIn(Transaction receiver) {
            if (transaction == receiver) {
                return;
            }
            StampEntity<?> oldStamp = Entity.getStamp(editStamp.nid());
            // The emptied transaction was canceled, which gave its stamp a canceled version; the
            // stamp's state, author, module and path are those of the version before it.
            StampEntityVersion tuple = null;
            for (Object version : oldStamp.versions()) {
                if (((StampEntityVersion) version).time() != Long.MIN_VALUE) {
                    tuple = (StampEntityVersion) version;
                }
            }
            if (tuple == null) {
                throw new IllegalStateException("The edit stamp has no version before its cancellation: "
                        + EntityText.diagnostic(oldStamp));
            }
            StampEntity<?> newStamp = receiver.getStamp(tuple.state(), Long.MAX_VALUE, tuple.authorNid(),
                    tuple.moduleNid(), tuple.pathNid());
            if (workingVersion.stampNid() == oldStamp.nid()) {
                boolean wasSaved = workingVersion == saved;
                workingVersion = createVersionWithStamp(workingVersion, newStamp.nid());
                if (wasSaved) {
                    saved = workingVersion;     // the moved version is the one saved
                }
            }
            EDITABLE_VERSION_CACHE.asMap().remove(new EditableVersionKey(observableVersion.nid(), oldStamp.nid()), this);
            editStamp = ObservableEntity.packagePrivateGetStamp(newStamp);
            EDITABLE_VERSION_CACHE.asMap().putIfAbsent(new EditableVersionKey(observableVersion.nid(), newStamp.nid()), this);
            transaction = receiver;
        }

        /**
         * Discards all cached changes and reverts to the original version.
         * <p>         * Implements {@link EditableVersion#reset()}.
         */
        @Override
        public void reset() {
            workingVersion = (V) observableVersion.getVersionRecord();
        }

        /**
         * Returns the observable chronology containing this editable version.
         * <p>         * <b>Note:</b> Currently returns the entity containing the version.
         * This is a forward-compatible implementation for potential future
         * entity-level editing features.
         */
        public ObservableEntity<?> getObservableChronology() {
            return observableEntity;
        }

        /**
         * Creates a new version with the specified stamp nid.
         * Subclasses must implement this to provide type-specific version creation.
         */
        protected abstract V createVersionWithStamp(V version, long stampNid);

        /**
         * Creates an analogue (entity record) containing the specified version.
         * Subclasses must implement this to provide type-specific entity creation.
         */
        protected abstract Entity<?> createAnalogue(V version);

        /**
         * Factory interface for creating editable versions.
         */
        @FunctionalInterface
        interface EditableVersionFactory<OC extends ObservableEntity<? extends EntityVersion>,
                OV extends ObservableEntityVersion,
                V extends EntityVersion,
                OEV extends ObservableEntityVersion.Editable<OC, OV, V>> {
            OEV create(OC observableChronology, OV observableVersion, ObservableStamp editStamp, Transaction transaction);
        }
    }

    /**
     * Composite key combining component nid and stamp nid for cache lookup.
     * <p>     * This record ensures that each combination of component (entity) and stamp
     * maps to exactly one canonical editable version instance.
     *
     * @param nid the nid of the component (entity) whose version is being edited
     * @param stampNid the nid of the ObservableStamp (typically identifying the author)
     */
    record EditableVersionKey(long nid, long stampNid) {}

    /**
     * Caffeine cache with weak values ensuring canonical editable versions.
     * <p>     * Uses weak references so that editable versions are automatically garbage collected
     * when no longer referenced by GUI components or application code, preventing memory leaks
     * from unused editing sessions.
     * <p>     * The cache is thread-safe and lock-free, avoiding the need for synchronized blocks
     * while maintaining the canonical instance guarantee.
     */
    private static final Cache<EditableVersionKey, EditableVersion>
            EDITABLE_VERSION_CACHE =
            Caffeine.newBuilder()
                    .weakValues()
                    .build();

    /**
     * Forgets the canonical editable version of a component under a stamp, so the next edit of the
     * component under that stamp starts from the versions the component then holds. A version
     * withdrawn from a transaction that goes on would otherwise leave its editable behind, and the
     * component written again under the same stamp would be compared with what was withdrawn: the
     * same values written again would count as no change, and nothing would be saved.
     *
     * @param nid      the nid of the component
     * @param stampNid the nid of the stamp its editable version was made for
     */
    static void forgetEditable(long nid, long stampNid) {
        EDITABLE_VERSION_CACHE.invalidate(new EditableVersionKey(nid, stampNid));
    }

    /**
     * Gets or creates the canonical editable version for the given observable version and stamp.
     * <p>     * <b>Canonical Instance Guarantee:</b> For any given combination of ObservableVersion and ObservableStamp,
     * this method will always return the same Editable instance. Multiple calls with the same
     * stamp will return the exact same object reference.
     * <p>     * This ensures that all GUI components binding to the same stamp for editing share the same working copy,
     * preventing inconsistent state.
     * <p>     * <b>Thread-Safe and Lock-Free:</b> Uses Caffeine's atomic get-or-create operation, avoiding the need
     * for synchronized blocks while maintaining the canonical instance guarantee under concurrent access.
     *
     * @param observableVersion the ObservableVersion to create an editable version for
     * @param editStamp the ObservableStamp identifying the editor (typically the author)
     * @param mappingFunction "maps" the key to a new instance if needed
     * @return the canonical editable version for this version+stamp combination
     */
    static <OE extends ObservableEntity<? extends EntityVersion>,
            OV extends ObservableEntityVersion,
            V extends EntityVersion,
            OEV extends ObservableEntityVersion.Editable<OE, OV, V>>

    OEV getOrCreate(OE observableEntity,
                    OV observableVersion,
                    ObservableStamp editStamp,
                    Transaction transaction,
                    Editable.EditableVersionFactory<OE, OV, V, OEV> mappingFunction) {
        // Create a composite key using the component's nid (not version nid - versions don't have their own nid)
        // Caffeine's get() with mapping function is atomic and thread-safe
        // If the key exists, returns the existing value
        // If the key doesn't exist, calls the mappingFunction function exactly once and caches the result
        return (OEV) EDITABLE_VERSION_CACHE.get(new EditableVersionKey(observableVersion.nid(), editStamp.nid()),
                k -> mappingFunction.create(observableEntity, observableVersion, editStamp, transaction));
    }
}
