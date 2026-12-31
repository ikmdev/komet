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
package dev.ikm.komet.kview.controls;

import dev.ikm.tinkar.common.alert.AlertCategory;
import dev.ikm.tinkar.common.alert.AlertObject;
import dev.ikm.tinkar.common.alert.AlertStreams;
import dev.ikm.tinkar.common.alert.AlertType;
import dev.ikm.tinkar.common.id.PublicIdStringKey;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.common.util.broadcast.Broadcaster;
import dev.ikm.tinkar.common.util.broadcast.SimpleBroadcaster;
import dev.ikm.tinkar.common.util.broadcast.Subscriber;
import dev.ikm.tinkar.entity.Entity;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The changes committed in Komet that did not reach the IKE Service and can be published again.
 *
 * <p>The plugin that sends them (komet-grpc-plugin's {@code CommitOutcomes}, which holds the same
 * stream ids) says which they are, by their stamps, and sends them again when asked. On a local
 * knowledge base there is nobody to say so, and there are none.
 */
public final class UnsentChanges {

    /**
     * Information: the nids of the stamps, then those of the components, then the {@link Rest}, in the
     * description, separated by semicolons. Success: the service is back, as the title says.
     */
    public static final PublicIdStringKey<Broadcaster<AlertObject>> STREAM = new PublicIdStringKey<>(
            PublicIds.of("0f1c5a86-8a53-4d0e-9a51-6f3f1f0d2b64"), "unsent changes");
    /** Stamps to send again, likewise; none to ask only which there are. */
    public static final PublicIdStringKey<Broadcaster<AlertObject>> REQUESTS = new PublicIdStringKey<>(
            PublicIds.of("b7d7f1de-3c0b-4a4c-8a0c-51f0d6a9c7e2"), "send changes again");

    private static final SimpleBroadcaster<Set<Long>> CHANGES = new SimpleBroadcaster<>();
    private static volatile Set<Long> stampNids = Set.of();
    private static volatile Set<Long> componentNids = Set.of();
    private static volatile Rest rest = Rest.NONE;
    private static volatile Consumer<String> onReconnected = _ -> { };

    /** Held here because the stream holds its subscribers weakly. */
    private static final Subscriber<AlertObject> NEWS = news -> {
        if (news.getAlertType() == AlertType.SUCCESS) {
            onReconnected.accept(news.getAlertTitle());
        } else if (news.getAlertType() == AlertType.INFORMATION) {
            String[] parts = news.getAlertDescription().split(";", -1);
            componentNids = parts.length > 1 ? nids(parts[1]) : Set.of();
            rest = parts.length > 2 ? Rest.valueOf(parts[2]) : Rest.NONE;
            stampNids = nids(parts[0]);
            CHANGES.dispatch(stampNids);
        }
    };

    static {
        AlertStreams.get(STREAM).addSubscriberWithWeakReference(NEWS);
        request("");    // what failed before anything here asked
    }

    /** What the service does not have besides the changes that can be published again. */
    public enum Rest {
        NONE,
        /** A commit is on its way. */
        SENDING,
        /** Changes the service refused or has no pattern for. */
        ONLY_IN_KOMET
    }

    private UnsentChanges() {
    }

    private static Set<Long> nids(String separatedByCommas) {
        return separatedByCommas.isEmpty() ? Set.of()
                : Arrays.stream(separatedByCommas.split(",")).map(Long::valueOf).collect(Collectors.toUnmodifiableSet());
    }

    /** The nids of the components with a version that can be published again. */
    public static Set<Long> componentNids() {
        return componentNids;
    }

    public static Rest rest() {
        return rest;
    }

    /** Whether the version with this stamp can be published again. */
    public static boolean isUnsent(long stampNid) {
        return stampNids.contains(stampNid);
    }

    /** Whether any version of the entity can be published again. */
    public static boolean isUnsent(Entity<?> entity) {
        Set<Long> unsent = stampNids;
        return !unsent.isEmpty() && entity.versions().anySatisfy(version -> unsent.contains(version.stampNid()));
    }

    /**
     * Has the entities' unsent versions sent again, with whatever they need that is unsent too. Returns
     * when that is done; what came of it is told as after a commit, so {@link CommitCheck} follows it.
     *
     * @param entities the entities as they are in the store
     */
    public static void sendAgain(Collection<? extends Entity<?>> entities) {
        Set<Long> unsent = stampNids;
        Set<Long> asked = new HashSet<>();
        entities.forEach(entity -> entity.versions().forEach(version -> {
            if (unsent.contains(version.stampNid())) {
                asked.add(version.stampNid());
            }
        }));
        if (!asked.isEmpty()) {
            request(asked.stream().map(String::valueOf).collect(Collectors.joining(",")));
        }
    }

    /**
     * Tells of each change to which versions are unsent, on the thread that sent them.
     *
     * @param subscriber held weakly: keep it for as long as it is to be told
     */
    public static void addSubscriberWithWeakReference(Subscriber<Set<Long>> subscriber) {
        CHANGES.addSubscriberWithWeakReference(subscriber);
    }

    public static void removeSubscriber(Subscriber<Set<Long>> subscriber) {
        CHANGES.removeSubscriber(subscriber);
    }

    /**
     * Sets what is given the message that the service is back after an outage the user was told of; it is
     * called on any thread.
     */
    public static void setOnReconnected(Consumer<String> newOnReconnected) {
        onReconnected = newOnReconnected;
    }

    private static void request(String stampNids) {
        AlertStreams.get(REQUESTS).dispatch(new AlertObject("Send changes again", stampNids,
                AlertType.INFORMATION, AlertCategory.COMMIT));
    }
}
