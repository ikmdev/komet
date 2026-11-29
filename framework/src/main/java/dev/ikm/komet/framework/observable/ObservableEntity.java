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

import org.eclipse.collections.impl.map.mutable.primitive.LongObjectHashMap;
import org.eclipse.collections.api.map.primitive.MutableLongObjectMap;
import static dev.ikm.tinkar.events.EntityVersionChangeEvent.VERSION_UPDATED;
import static dev.ikm.tinkar.events.FrameworkTopics.VERSION_CHANGED_TOPIC;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import dev.ikm.tinkar.events.EntityVersionChangeEvent;
import dev.ikm.tinkar.events.EvtBusFactory;
import dev.ikm.tinkar.common.util.broadcast.Subscriber;
import dev.ikm.tinkar.component.FieldDataType;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.ConceptEntity;
import dev.ikm.tinkar.entity.ConceptRecord;
import dev.ikm.tinkar.entity.ConceptVersionRecord;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.EntityService;
import dev.ikm.tinkar.entity.EntityText;
import dev.ikm.tinkar.entity.EntityVersion;
import dev.ikm.tinkar.entity.PatternEntity;
import dev.ikm.tinkar.entity.PatternEntityVersion;
import dev.ikm.tinkar.entity.PatternRecord;
import dev.ikm.tinkar.entity.SemanticEntity;
import dev.ikm.tinkar.entity.SemanticRecord;
import dev.ikm.tinkar.entity.SemanticVersionRecord;
import dev.ikm.tinkar.entity.StampEntity;
import dev.ikm.tinkar.entity.StampRecord;
import dev.ikm.tinkar.terms.EntityBinding;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyProperty;
import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.list.MutableList;
import org.eclipse.collections.api.list.primitive.ImmutableLongList;
import org.eclipse.collections.api.map.primitive.MutableIntObjectMap;
import org.eclipse.collections.impl.map.mutable.primitive.IntObjectHashMap;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * JavaFX-compatible observable wrapper for immutable Tinkar entities, providing reactive property bindings
 * for UI components and change notification support.
 * <p>{@code ObservableEntity} bridges the gap between immutable Tinkar entities and JavaFX's reactive
 * programming model by wrapping {@link Entity} instances with JavaFX properties. This enables direct
 * binding to UI controls, automatic UI updates when entity data changes, and listener registration for
 * entity version changes.
 *
 * <h2>What is an ObservableEntity?</h2>
 * <p>An {@code ObservableEntity} is a <b>mutable, observable wrapper</b> around an immutable {@link Entity}
 * that provides:
 * <ul>
 *   <li><b>JavaFX Properties:</b> Expose entity data as {@link javafx.beans.property.Property} objects
 *       for direct UI binding (e.g., {@code label.textProperty().bind(concept.descriptionProperty())})</li>
 *   <li><b>Change Notifications:</b> Automatically notify observers when the underlying entity versions
 *       are updated or new versions are committed</li>
 *   <li><b>Canonical Instances:</b> Maintain a single in-memory instance per NID (while strongly referenced),
 *       ensuring all observers see consistent state</li>
 *   <li><b>Thread Safety:</b> Require JavaFX application thread for access, enforcing proper UI threading</li>
 * </ul>
 *
 * <h2>Four Observable Entity Types</h2>
 * <p>This sealed interface has four permitted implementations mirroring the four entity types:
 * <ul>
 *   <li>{@link ObservableConcept} - Observable wrapper for {@link ConceptEntity}</li>
 *   <li>{@link ObservableSemantic} - Observable wrapper for {@link SemanticEntity}</li>
 *   <li>{@link ObservablePattern} - Observable wrapper for {@link PatternEntity}</li>
 *   <li>{@link ObservableStamp} - Observable wrapper for {@link StampEntity}</li>
 * </ul>
 *
 * <h2>⚠️ How to Access: Use ObservableEntityHandle</h2>
 * <p><b>DO NOT</b> call the static {@code get()} methods on this class directly. They are deprecated and
 * will be made module-internal in a future release. Instead, use {@link ObservableEntityHandle}, which
 * provides a fluent, type-safe API for accessing observable entities.
 *
 * <p><b>Why Use ObservableEntityHandle?</b>
 * <ul>
 *   <li><b>Type Safety:</b> Compile-time checks ensure you're working with the correct entity type
 *       (Concept, Semantic, Pattern, or Stamp)</li>
 *   <li><b>Null Safety:</b> Explicit handling of absent entities via {@link java.util.Optional} or
 *       fluent conditional methods</li>
 *   <li><b>Composability:</b> Chain operations fluently without manual type checks or casts</li>
 *   <li><b>Three Access Patterns:</b> Side effects ({@code ifXxx}), safe extraction ({@code asXxx}),
 *       or direct assertion ({@code expectXxx}) - choose the right pattern for your use case</li>
 * </ul>
 *
 * <p><b>Correct Usage Examples</b>
 * <pre>{@code
 * // ✅ CORRECT: Use ObservableEntityHandle for type-safe access
 * ObservableConcept concept = ObservableEntityHandle.getConceptOrThrow(conceptNid);
 * titleLabel.textProperty().bind(concept.descriptionProperty());
 *
 * // ✅ CORRECT: Fluent API with type checking
 * ObservableEntityHandle.get(nid)
 *     .ifConcept(concept -> {
 *         titleLabel.textProperty().bind(concept.descriptionProperty());
 *         statusIcon.visibleProperty().bind(concept.activeProperty());
 *     })
 *     .ifSemantic(semantic -> bindSemanticFields(semantic))
 *     .ifAbsent(() -> showNotFound());
 *
 * // ✅ CORRECT: Safe Optional-based extraction
 * ObservableEntityHandle.get(userInputNid)
 *     .asConcept()
 *     .ifPresent(concept -> displayLabel.setText(concept.description()));
 *
 * // ❌ WRONG: Unchecked cast (bypasses type checking)
 * ObservableConcept concept = (ObservableConcept) ObservableEntityHandle.get(conceptNid).orNull(); // DON'T DO THIS
 * }</pre>
 *
 * <h2>When to Use ObservableEntity vs Entity</h2>
 * <table style="border: 1px solid black; border-collapse: collapse;">
 * <caption>ObservableEntity vs Entity Comparison</caption>
 * <tr>
 *   <th>Use Case</th>
 *   <th>Use Entity</th>
 *   <th>Use ObservableEntity</th>
 * </tr>
 * <tr>
 *   <td><b>UI Binding</b></td>
 *   <td>❌ Not reactive</td>
 *   <td>✅ Direct property binding</td>
 * </tr>
 * <tr>
 *   <td><b>Change Notifications</b></td>
 *   <td>❌ Manual polling</td>
 *   <td>✅ Automatic listeners</td>
 * </tr>
 * <tr>
 *   <td><b>Threading</b></td>
 *   <td>✅ Any thread</td>
 *   <td>⚠️ JavaFX thread only</td>
 * </tr>
 * <tr>
 *   <td><b>Immutability</b></td>
 *   <td>✅ Fully immutable</td>
 *   <td>⚠️ Mutable wrapper</td>
 * </tr>
 * <tr>
 *   <td><b>Calculations/Logic</b></td>
 *   <td>✅ Preferred</td>
 *   <td>❌ Unnecessary overhead</td>
 * </tr>
 * <tr>
 *   <td><b>Background Processing</b></td>
 *   <td>✅ Thread-safe</td>
 *   <td>❌ Requires Platform.runLater()</td>
 * </tr>
 * </table>
 *
 * <h2>Canonical Instance Pool</h2>
 * <p>The {@link #CANONICAL_INSTANCES} cache ensures that for any given NID, only one
 * {@code ObservableEntity} instance exists in memory at a time (while strongly referenced). This is
 * critical for JavaFX property binding - all UI components must observe the <b>exact same object</b>
 * to receive change notifications. The cache uses weak references, allowing automatic cleanup when
 * no UI components or code hold references to the entity.
 *
 * <h2>Thread Safety Requirements</h2>
 * <p><b>⚠️ IMPORTANT:</b> All {@code ObservableEntity} access must occur on the JavaFX application thread.
 * Attempting to access from other threads will throw {@link RuntimeException}. If you need entity data
 * in background threads, use immutable {@link Entity} instead, then wrap in {@code ObservableEntity}
 * on the JavaFX thread when updating UI.
 *
 * <pre>{@code
 * // Background thread
 * CompletableFuture.supplyAsync(() -> {
 *     // Use immutable Entity for calculations
 *     Entity<?> entity = EntityHandle.get(nid).expectEntity();
 *     return computeResult(entity);
 * }).thenAccept(result -> {
 *     // Switch to JavaFX thread for UI updates
 *     Platform.runLater(() -> {
 *         ObservableConcept concept = ObservableEntityHandle.getConceptOrThrow(nid);
 *         resultLabel.textProperty().bind(concept.descriptionProperty());
 *     });
 * });
 * }</pre>
 *
 * <h2>Working with Snapshots for View-Specific Access</h2>
 * <p>While {@code ObservableEntity} gives you access to <i>all</i> versions of an entity, you typically need
 * to work within a specific <b>view context</b> - seeing only the versions visible on certain development
 * paths, in certain modules, or at a specific point in time. This is where {@link ObservableEntitySnapshot}
 * becomes essential.
 *
 * <p><b>What Are Snapshots?</b>
 * <p>An {@link ObservableEntitySnapshot} is a view-specific projection that:
 * <ul>
 *   <li><b>Filters versions</b> according to {@link ViewCalculator} coordinates (path, module, time, language)</li>
 *   <li><b>Categorizes versions</b> into latest (current), historic (superseded), contradicted (conflicts), and uncommitted (unsaved)</li>
 *   <li><b>Enables "time travel"</b> - see what the entity looked like at previous points in time</li>
 *   <li><b>Provides processing tools</b> - filter, sort, and analyze versions within the view context</li>
 * </ul>
 *
 * <p><b>Why Use Snapshots?</b>
 * <p><b>Problem:</b> Directly using {@code ObservableEntity} gives you all versions, but you need to determine
 * which ones are "current" for a specific user's view, which are historic, and which represent conflicts.
 * <p><b>Solution:</b> {@link ObservableEntitySnapshot} automatically applies view coordinates and categorizes
 * versions, giving you instant access to:
 * <ul>
 *   <li>The latest version(s) visible in this view</li>
 *   <li>Any contradictions (multiple "current" versions on different paths)</li>
 *   <li>Historic versions (what it looked like before recent changes)</li>
 *   <li>Uncommitted local changes not yet saved</li>
 * </ul>
 *
 * <p><b>Creating Snapshots via ObservableEntityHandle</b>
 * <p>Always create snapshots using {@link ObservableEntityHandle}, never by calling deprecated methods or
 * constructing directly:
 *
 * <pre>{@code
 * // ✅ CORRECT: Type-safe snapshot creation
 * ViewCalculator viewCalc = // ... from ViewCoordinateRecord
 * ObservableConceptSnapshot snapshot = 
 *     ObservableEntityHandle.getConceptSnapshotOrThrow(conceptNid, viewCalc);
 *
 * // ✅ CORRECT: Fluent API with snapshot
 * ObservableEntityHandle.get(nid)
 *     .ifConceptGetSnapshot(viewCalc, snapshot -> {
 *         Latest<ObservableConceptVersion> latest = snapshot.getLatestVersion();
 *         if (latest.contradictions().isEmpty()) {
 *             // Single current version
 *             displayVersion(latest.get());
 *         } else {
 *             // Multiple current versions - show conflict
 *             showConflictDialog(latest);
 *         }
 *     });
 *
 * // ✅ CORRECT: Time travel through history
 * ObservableConceptSnapshot snapshot = 
 *     ObservableEntityHandle.getConceptSnapshotOrThrow(nid, viewCalc);
 * for (ObservableConceptVersion historic : snapshot.getHistoricVersions()) {
 *     displayHistoricVersion(historic);
 * }
 * }</pre>
 *
 * <p><b>Observable Entity vs Snapshot Decision Guide</b>
 * <table style="border: 1px solid black; border-collapse: collapse;">
 * <caption>When to Use ObservableEntity vs ObservableEntitySnapshot</caption>
 * <tr>
 *   <th>Scenario</th>
 *   <th>Use ObservableEntity</th>
 *   <th>Use ObservableEntitySnapshot</th>
 * </tr>
 * <tr>
 *   <td><b>Direct property binding</b></td>
 *   <td>✅ Bind to properties directly</td>
 *   <td>❌ Not needed</td>
 * </tr>
 * <tr>
 *   <td><b>View-specific version filtering</b></td>
 *   <td>❌ Shows all versions</td>
 *   <td>✅ Filters by view coordinates</td>
 * </tr>
 * <tr>
 *   <td><b>Determining "current" version</b></td>
 *   <td>❌ Manual calculation needed</td>
 *   <td>✅ Automatic categorization</td>
 * </tr>
 * <tr>
 *   <td><b>Detecting contradictions</b></td>
 *   <td>❌ Manual analysis required</td>
 *   <td>✅ Built-in detection</td>
 * </tr>
 * <tr>
 *   <td><b>Version history/"time travel"</b></td>
 *   <td>⚠️ All history, no filtering</td>
 *   <td>✅ View-filtered history</td>
 * </tr>
 * <tr>
 *   <td><b>Change notifications</b></td>
 *   <td>✅ Automatic via properties</td>
 *   <td>⚠️ Snapshot is point-in-time</td>
 * </tr>
 * </table>
 * <p><b>Rule of Thumb:</b> Use {@code ObservableEntity} for direct UI binding and change notifications.
 * Use {@link ObservableEntitySnapshot} when you need to determine what's "current" vs "historic" vs
 * "contradicting" within a specific view context, or when implementing version history/audit features.
 *
 * @param <OV> the observable version type ({@link ObservableConceptVersion}, {@link ObservableSemanticVersion}, etc.)
 * @see ObservableEntityHandle
 * @see ObservableEntitySnapshot
 * @see ObservableConcept
 * @see ObservableSemantic
 * @see ObservablePattern
 * @see ObservableStamp
 * @see Entity
 */
public abstract sealed class ObservableEntity<OV extends ObservableEntityVersion<?,?>>
        implements Entity<OV>, ObservableComponent
        permits ObservableConcept, ObservablePattern, ObservableSemantic, ObservableStamp {

    /**
     * Canonical object pool ensuring a single in-memory instance per entity using weak references.
     * <p>     * When an entity is in memory, all observers operate on the same object instance, ensuring
     * all changes are visible to all observers. Weak references allow automatic cleanup when
     * no observers hold the entity anymore.
     *
     * <p><b>Migration from SOFT to WEAK References</b>
     * <p>     * <b>Previous Implementation:</b> Used SOFT references via {@code ConcurrentReferenceHashMap}.
     * <p>     * <b>Current Implementation:</b> Uses WEAK references via Caffeine cache with {@code weakValues()}.
     *
     * <p><b>Why WEAK is Superior for This Use Case</b>
     * <ul>
     *   <li><b>Immediate Cleanup:</b> Entities are GC'd as soon as all observers release them
     *       (no strong references remain). This prevents memory buildup from unused entities.</li>
     *   <li><b>"Flyweight While In Use" Semantics:</b> Shared instance during active use
     *       (UI bound, listeners attached), automatic cleanup when done.</li>
     *   <li><b>Predictable Memory Behavior:</b> No accumulation of unused entities waiting
     *       for memory pressure. Memory is reclaimed promptly when observers are done.</li>
     * </ul>
     *
     * <p><b>Why NOT SOFT References</b>
     * <ul>
     *   <li><b>SOFT references persist too long:</b> They're only cleared when the JVM is
     *       under memory pressure, which may not occur even when entities are no longer needed.</li>
     *   <li><b>Memory Accumulation:</b> Unused entities can accumulate indefinitely if memory
     *       pressure doesn't trigger GC, defeating the purpose of automatic cleanup.</li>
     *   <li><b>Unpredictable Cleanup:</b> Cleanup timing depends on JVM memory state rather
     *       than actual usage, making behavior less deterministic.</li>
     * </ul>
     *
     * <p><b>Behavior Guarantee</b>
     * <p>     * While any code holds a strong reference to an {@code ObservableEntity} (e.g., stored in
     * a variable, bound to UI, registered as listener), the entity remains in the cache and all
     * code accessing the same nid receives the same instance. When all strong references are
     * released, GC can collect the entity and the cache entry is automatically cleared.
     *
     * <p><b>Implementation Notes</b>
     * <p>     * Migrated from legacy {@code ConcurrentReferenceHashMap} (2600 lines, pre-Java 8
     * segment-based locking) to modern Caffeine cache (actively maintained, optimized for
     * Java 8+ with better concurrency characteristics and cleaner API).
     *
     * @see com.github.benmanes.caffeine.cache.Cache
     * @see java.lang.ref.WeakReference
     */
    protected static final Cache<Long, ObservableEntity> CANONICAL_INSTANCES =
            Caffeine.newBuilder()
                    .weakValues()
                    .build();
    private static final EntityChangeSubscriber ENTITY_CHANGE_SUBSCRIBER = new EntityChangeSubscriber();

    static {
        Entity.provider().addSubscriberWithWeakReference(ENTITY_CHANGE_SUBSCRIBER);
    }

    private final FeatureList<OV> versionSetAsList;

    private MutableLongObjectMap<OV> versionPropertyMap = new LongObjectHashMap<>();

    final private AtomicReference<Entity<?>> entityReference;


    ReadOnlyObjectWrapper<Feature<ObservableChronology>> featureProperty =
            new ReadOnlyObjectWrapper<>(null, this.getClass().getSimpleName() + " as Feature Wrapper",  (ObservableChronology) this);

    /**
     * Saves the uncommited entity version to the DB and fires event (VERSION_UPDATED).
     * it also adds the version to the versionProperty list.
     * @param analogue the entity record
     * @param newVersionRecord entity version record
     */
    public void saveToDB(Entity<?> analogue, EntityVersion newVersionRecord , EntityVersion oldVersionRecord) {
        Entity.provider().putEntity(analogue);
        tookVersion(newVersionRecord);
    }

    /**
     * Saves the uncommitted version as {@link #saveToDB} does, withdrawing in the same write the
     * entity's version under another uncommitted stamp of its transaction
     * ({@link dev.ikm.tinkar.entity.EntityService#putEntityReplacingVersion}), so the new version
     * replaces it rather than committing beside it (IKE-Network/ike-issues#1326).
     *
     * @param analogue          the entity record
     * @param newVersionRecord  entity version record
     * @param oldVersionRecord  the version edited
     * @param replacedStampNid  the uncommitted stamp whose version leaves the entity
     */
    void saveToDBReplacing(Entity<?> analogue, EntityVersion newVersionRecord, EntityVersion oldVersionRecord,
                           long replacedStampNid) {
        // The analogue is built on the entity as stored, which still holds the version replaced.
        Entity.provider().putEntityReplacingVersion(withoutVersion(analogue, replacedStampNid), replacedStampNid);
        updateVersions(EntityHandle.get(nid()).expectEntity());
        tookVersion(newVersionRecord);
    }

    private static Entity<?> withoutVersion(Entity<?> entity, long stampNid) {
        for (EntityVersion version : entity.versions()) {
            if (version.stampNid() == stampNid) {
                return switch (entity) {
                    case ConceptRecord concept -> concept.without((ConceptVersionRecord) version).build();
                    case SemanticRecord semantic -> semantic.without((SemanticVersionRecord) version).build();
                    case PatternRecord pattern -> pattern.without((PatternEntityVersion) version).build();
                    default -> throw new IllegalStateException("Only a concept's, a semantic's or a pattern's version is replaced: "
                            + EntityText.diagnostic(entity));
                };
            }
        }
        return entity;
    }

    private void tookVersion(EntityVersion newVersionRecord) {
        // The put has refreshed this instance already when it is the canonical one; otherwise take
        // the version here, in place when it is held, so the map and the version list stay one set.
        OV held = versionPropertyMap.get(newVersionRecord.stampNid());
        if (held == null) {
            OV wrapped = wrap(newVersionRecord);
            versionPropertyMap.put(newVersionRecord.stampNid(), wrapped);
            versionSetAsList.add(wrapped);
        } else if (held.getVersionRecord() != newVersionRecord) {
            held.setVersionInternal(newVersionRecord);
        }
        EvtBusFactory.getDefaultEvtBus()
                .publish(VERSION_CHANGED_TOPIC, new EntityVersionChangeEvent(this, VERSION_UPDATED, newVersionRecord));
    }

    ObservableEntity(Entity<?> entity) {
        Entity<?> entityClone = switch (entity) {
            case ConceptRecord conceptEntity -> conceptEntity.analogueBuilder().build();

            case PatternRecord patternEntity -> patternEntity.analogueBuilder().build();

            case SemanticRecord semanticEntity -> semanticEntity.analogueBuilder().build();

            case StampRecord stampEntity -> stampEntity.analogueBuilder().build();

            default -> throw new UnsupportedOperationException("Can't handle: " + entity);
        };
        this.versionSetAsList = FeatureList.makeEmptyList(FeatureKey.Entity.VersionSet(entity.nid()),
                EntityBinding.Component.pattern(), EntityBinding.Component.versionsFieldDefinitionIndex(), this);

        this.entityReference = new AtomicReference<>(entityClone);
        MutableLongObjectMap<EntityVersion> byStamp = versionsByStamp(entity);
        for (EntityVersion version : entity.versions()) {
            if (byStamp.get(version.stampNid()) == version) {
                OV wrappedVersion = wrap(version);
                versionPropertyMap.put(version.stampNid(), wrappedVersion);
                versionSetAsList.add(wrappedVersion);
            }
        }
    }

    /**
     * The entity's versions keyed by stamp, one per stamp. Only a stamp holds more than one: a
     * committed stamp keeps the uncommitted version its transaction began with beside the commit
     * ({@link StampRecord#withoutSupersededUncommittedVersions()}), and the commit supersedes it.
     */
    private static MutableLongObjectMap<EntityVersion> versionsByStamp(Entity<?> entity) {
        MutableLongObjectMap<EntityVersion> byStamp = new LongObjectHashMap<>();
        for (EntityVersion version : entity.versions()) {
            EntityVersion held = byStamp.get(version.stampNid());
            if (held == null || held.time() == Long.MAX_VALUE) {
                byStamp.put(version.stampNid(), version);
            }
        }
        return byStamp;
    }

    public ReadOnlyProperty<Feature<ObservableChronology>> featureProperty() {
        return featureProperty.getReadOnlyProperty();
    }

    protected abstract OV wrap(EntityVersion version);

    /**
     * Package-private method for internal use by ObservableEntityHandle.
     * External code should use {@link ObservableEntityHandle#getSnapshot(int, ViewCalculator)}.
     */
    static <OE extends ObservableEntity<OV>, OV extends ObservableEntityVersion<?,EV>, EV extends EntityVersion>
    ObservableEntitySnapshot<OE, OV> packagePrivateGetSnapshot(long nid, ViewCalculator calculator) {
        return packagePrivateGet(EntityHandle.get(nid).orNull()).getSnapshot(calculator);
    }

    public abstract ObservableEntitySnapshot<?,?> getSnapshot(ViewCalculator calculator);

    /**
     * Package-private method for internal use by ObservableEntityHandle.
     * External code should use {@link ObservableEntityHandle#get(int)}.
     */
    static <OE extends ObservableEntity> OE packagePrivateGet(Entity<? extends EntityVersion> entity) {
        if (!Platform.isFxApplicationThread()) {
            //Throw exception since we need to get the version using JavaFx thread.
            throw new RuntimeException( "Invalid calling thread.");
        }
        if (entity instanceof ObservableEntity<?> observableEntity) {
            return (OE) observableEntity;
        }
        // Get-or-create without Caffeine's compute: construction wraps versions, which looks up
        // other observables, and a compute must not reenter the cache. The JavaFX thread is the
        // only caller, so the check and the put cannot race.
        ObservableEntity observableEntity = CANONICAL_INSTANCES.getIfPresent(entity.nid());
        if (observableEntity == null) {
            observableEntity = switch (entity) {
                case ConceptEntity conceptEntity -> new ObservableConcept(conceptEntity);
                case PatternEntity patternEntity -> new ObservablePattern(patternEntity);
                case SemanticEntity semanticEntity -> new ObservableSemantic(semanticEntity);
                case StampEntity stampEntity -> new ObservableStamp(stampEntity);
                default -> throw new UnsupportedOperationException("Can't handle: " + entity);
            };
            CANONICAL_INSTANCES.put(entity.nid(), observableEntity);
        }
        observableEntity.updateVersions(entity);
        return (OE) observableEntity;
    }
    /**
     * Brings the canonical observable of the entity, when one is held, up to the entity as stored
     * now; when none is held, nothing is observing the entity and there is nothing to update.
     *
     * <p>When nothing is stored under the nid, the observable is left as it is: there is no stored
     * entity to bring it up to. A new component's builder in {@link ObservableComposer} wraps its
     * record in an observable and puts the component in the transaction before the record is
     * saved, so a transaction canceled before the save asks for a refresh of a component the store
     * never held.</p>
     *
     * @param nid the entity's nid
     */
    static void refresh(long nid) {
        ObservableEntity<?> canonical = CANONICAL_INSTANCES.getIfPresent(nid);
        if (canonical != null) {
            Entity<? extends EntityVersion> stored = EntityHandle.get(nid).asEntity().orElse(null);
            if (stored != null) {
                canonical.updateVersions(stored);
            }
        }
    }

    static ObservableStamp packagePrivateGetStamp(StampEntity entity) {
        return packagePrivateGet((Entity<? extends EntityVersion>) entity);
    }
    static ObservableConcept packagePrivateGetConcept(ConceptEntity entity) {
        return packagePrivateGet((Entity<? extends EntityVersion>) entity);
    }
    static ObservablePattern packagePrivateGetPattern(PatternEntity entity) {
        return packagePrivateGet((Entity<? extends EntityVersion>) entity);
    }
    static ObservableSemantic packagePrivateGetSemantic(SemanticEntity entity) {
        return packagePrivateGet((Entity<? extends EntityVersion>) entity);
    }

    /**
     * Updates the versions in the versionProperty list.
     * This is the ONLY method that should update ObservableVersion data, triggered by EvtBus events.
     * @param newEntity
     */
    @SuppressWarnings("facade-check") // compares record instances, not the components they hold
    private void updateVersions(Entity<? extends EntityVersion> newEntity) {
        // Entities are immutable, so if the entity identities are the same, then the versions are also the same.
        // Versions are append only, but for one exception: an uncommitted version withdrawn from its
        // transaction (EntityService.putEntityReplacingVersion) leaves the entity, so it leaves here too.
        if (entityReference.get() != newEntity) {
            final AtomicBoolean changed = new AtomicBoolean(false);
            MutableLongObjectMap<EntityVersion> byStamp = versionsByStamp(newEntity);
            // Find if there is a changed version...
            for (EntityVersion newVersion: newEntity.versions()) {
                if (byStamp.get(newVersion.stampNid()) != newVersion) {
                    continue; // superseded by the stamp's commit
                }
                OV oldVersion = versionPropertyMap.get(newVersion.stampNid());
                // The time the observable last took. A version's own time() reads its stamp as
                // stored now, so it has already moved when the stamp is committed or canceled.
                long observedTime = oldVersion == null ? Long.MIN_VALUE : oldVersion.timeProperty().get();
                if (oldVersion == null) {
                    // New version - wrap and add
                    changed.set(true);
                    OV newWrappedVersion = wrap(newVersion);
                    versionPropertyMap.put(newVersion.stampNid(), newWrappedVersion);
                    versionSetAsList.add(newWrappedVersion);
                } else if (observedTime == Long.MAX_VALUE) {
                    // Uncommitted version being updated, committed or canceled - update in place via setVersionInternal
                    changed.set(true);
                    OV typedOldVersion = oldVersion;
                    typedOldVersion.setVersionInternal(newVersion);
                } else if (newVersion.time() != observedTime) {
                    if (newVersion.time() == Long.MAX_VALUE ) {
                        changed.set(true);
                        // We should rewrap the old value? This seems an odd state...
                        StringBuilder errorBuilder = new StringBuilder();
                        errorBuilder.append("New version is uncommitted, but old version is committed. \nNew version: ");
                        errorBuilder.append(newVersion);
                        errorBuilder.append(" \nOld version: ");
                        errorBuilder.append(oldVersion);
                        LOG.error(errorBuilder.toString());
                        throw new IllegalStateException(errorBuilder.toString());
                    } else {
                        throw new IllegalStateException("Version time mismatch: " + newVersion.time() + " != " + observedTime);
                    }
                }
            }
            for (long stampNid : versionPropertyMap.keySet().toArray()) {
                if (!byStamp.containsKey(stampNid)) {
                    changed.set(true);
                    versionSetAsList.remove(versionPropertyMap.remove(stampNid));
                }
            }
            if (changed.get()) {
                entityReference.set(newEntity);
            }
        }
    }

    /**
     * Package-private method for internal use by ObservableEntityHandle.
     * External code should use {@link ObservableEntityHandle#get(int)}.
     */
    static <OE extends ObservableEntity> OE packagePrivateGet(long nid) {
        return packagePrivateGet(EntityHandle.get(nid).orNull());
    }

    /**
     * Retrieves the entity associated with this {@code ObservableEntity}.
     *
     * This method accesses the entity reference field and retrieves the associated
     * entity. It provides a way for subclasses or other components within the
     * package to obtain the primary entity linked to this {@code ObservableEntity}.
     *
     * @return the entity associated with this {@code ObservableEntity}, or null if the entity reference is not set
     */
    protected Entity<?> entity() {
        return entityReference.get();
    }

    public MutableLongObjectMap<OV> versionPropertyMap() {
        return versionPropertyMap;
    }

    /**
     * The entity's versions as an observable list, one per stamp, in the order they were taken:
     * what {@link ObservableChangeChronology} listens to for versions arriving and leaving.
     */
    FeatureList<OV> versionList() {
        return versionSetAsList;
    }

    @Override
    public ImmutableList<OV> versions() {
        return Lists.immutable.ofAll(versionPropertyMap.values());
    }

    @Override
    public byte[] getBytes() {
        return entityReference.get().getBytes();
    }

    @Override
    public FieldDataType entityDataType() {
        return entityReference.get().entityDataType();
    }

    @Override
    public FieldDataType versionDataType() {
        return entityReference.get().versionDataType();
    }

    @Override
    public long nid() {
        return entityReference.get().nid();
    }

    @Override
    public long mostSignificantBits() {
        return entityReference.get().mostSignificantBits();
    }

    @Override
    public long leastSignificantBits() {
        return entityReference.get().leastSignificantBits();
    }

    @Override
    public ImmutableLongList additionalUuidLongs() {
        return entityReference.get().additionalUuidLongs();
    }

    /**
     * Returns the semantics that reference this entity's component, each wrapped as an
     * {@link ObservableSemantic}.
     * <p>The referencing semantics are resolved through
     * {@link EntityService#forEachSemanticForComponent(long, java.util.function.Consumer)} for this
     * entity's {@link #nid()}, and each is mapped to its canonical {@link ObservableSemantic} instance from the shared
     * {@link #CANONICAL_INSTANCES} pool (the same resolution path used by the other
     * {@code ObservableEntity} accessors). The returned list is a point-in-time projection of the
     * semantics present when this method is called; it is not a live view, so semantics added after
     * the call will not appear.
     *
     * @return an immutable {@link Iterable} of the {@link ObservableSemantic}s referencing this
     *         entity; empty if no semantic references it
     * @throws RuntimeException if called off the JavaFX application thread, since observable entities
     *         are resolved on the JavaFX application thread only
     */
    public Iterable<ObservableSemantic> getObservableSemanticList() {
        MutableList<ObservableSemantic> observableSemantics = Lists.mutable.empty();
        EntityService.get().forEachSemanticForComponent(nid(), semantic -> {
            ObservableSemantic observableSemantic = packagePrivateGetSemantic(semantic);
            observableSemantics.add(observableSemantic);
        });
        return observableSemantics.toImmutable();
    }

    /**
     * Returns this component's semantics for the given pattern as {@link ObservableSemantic}
     * instances — the observable, pattern-scoped analogue of {@link #getObservableSemanticList()}.
     * It hits the pattern index directly rather than enumerating all of the component's semantics;
     * coordinate filtering, if needed, is the caller's concern via a {@code ViewCalculator}.
     *
     * @param patternNid the pattern whose semantics referencing this component to return
     * @return the observable semantics of {@code patternNid} referencing this component; empty if none
     */
    public Iterable<ObservableSemantic> getObservableSemanticListOfPattern(long patternNid) {
        MutableList<ObservableSemantic> observableSemantics = Lists.mutable.empty();
        EntityService.get().forEachSemanticForComponentOfPattern(nid(), patternNid, semantic -> {
            ObservableSemantic observableSemantic = packagePrivateGetSemantic(semantic);
            observableSemantics.add(observableSemantic);
        });
        return observableSemantics.toImmutable();
    }


    // TODO: replace with JEP 502: Stable Values when finalized to allow lazy initialization of feature.
    final AtomicReference<FeatureWrapper> publicIdFeatureReference = new AtomicReference<>();
    private FeatureWrapper getPublicIdFeature() {
        return publicIdFeatureReference.updateAndGet(currentValue -> currentValue != null
                ? currentValue
                : makePublicIdFeature());
    }
    private FeatureWrapper makePublicIdFeature() {
        return new FeatureWrapper(this.publicId(),
                EntityBinding.Component.pattern().nid(),
                EntityBinding.Component.publicIdFieldDefinitionIndex(),
                this,
                FeatureKey.Entity.PublicId(this.nid()));
    }

    @Override
    public final ImmutableList<Feature<?>> getFeatures() {
        // TODO: replace with JEP 502: Stable Values when finalized to allow lazy initialization of feature lists.
        // TODO: Handle changes in StampCalculator.
        MutableList<Feature<?>> features = Lists.mutable.empty();

        // Public ID:
        features.add(getPublicIdFeature());
        // Versions
        features.add(this.versionSetAsList);

        for (OV version : versions()) {
            features.add(version);
        }

        addAdditionalChronologyFeatures(features);

        return features.toImmutable();
    }

    protected abstract void addAdditionalChronologyFeatures(MutableList<Feature<?>> features);

    public Feature<?> getFeature(FeatureKey featureKey) {
        return switch (featureKey) {
            case FeatureKey.ChronologyFeature chronologyFeatureKey -> getFeatures().select(feature -> chronologyFeatureKey.match(feature.featureKey())).getOnly();
            case FeatureKey.VersionFeature versionFeatureKey -> getVersion(versionFeatureKey.stampNid()).get().getFeature(versionFeatureKey);
        };
    }

    private static class EntityChangeSubscriber implements Subscriber<Long> {

        @Override
        public void onNext(Long nid) {
            // Only an entity something observes has a canonical instance to bring up to date.
            if (CANONICAL_INSTANCES.getIfPresent(nid) != null) {
                if (!Platform.isFxApplicationThread()) {
                    Platform.runLater(() -> refreshLogged(nid));
                } else {
                    refreshLogged(nid);
                }
            }
        }

        /** One entity that cannot be refreshed must not end the subscription for every other one. */
        private static void refreshLogged(long nid) {
            try {
                refresh(nid);
            } catch (RuntimeException e) {
                LOG.error("Could not refresh the observable of nid " + nid, e);
            }
        }
    }
}
