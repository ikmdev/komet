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
package dev.ikm.komet.kview.mvvm.view.search;

import dev.ikm.tinkar.common.service.RemoteConceptSearchService;
import dev.ikm.tinkar.common.service.ServiceLifecycleManager;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import javafx.application.Platform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.ToLongFunction;

/**
 * Loads the component a remote search result names, a concept or a pattern, from the server into this
 * session's store, so that the result can be opened as a local one is.
 */
public final class RemoteEntities {

    private static final Logger LOG = LoggerFactory.getLogger(RemoteEntities.class);

    /** Loads from the server Komet is connected to. */
    static final RemoteEntities FROM_SERVER = new RemoteEntities(ids -> ServiceLifecycleManager.get()
            .getRunningService(RemoteConceptSearchService.class)
            .orElseThrow(() -> new IllegalStateException("RemoteConceptSearchService not available"))
            .loadConceptWithSemantics(ids));

    private final ToLongFunction<List<UUID>> loader;

    /**
     * @param loader loads the component with the given UUIDs, with its semantics, and returns its nid
     */
    public RemoteEntities(ToLongFunction<List<UUID>> loader) {
        this.loader = loader;
    }

    /**
     * Loads a component in the background.
     *
     * @param publicIds the component's UUIDs
     * @param action    given the component, on the JavaFX Application Thread, once it is loaded
     */
    void load(List<UUID> publicIds, Consumer<Entity<?>> action) {
        Thread.ofVirtual().name("load-search-result").start(() -> {
            try {
                Entity<?> loaded = EntityHandle.get(loader.applyAsLong(publicIds)).orNull();
                if (loaded == null) {
                    LOG.warn("The server gave no component for {}", publicIds);
                    return;
                }
                Platform.runLater(() -> action.accept(loaded));
            } catch (RuntimeException e) {
                LOG.warn("Failed to load {} from the server: {}", publicIds, e.getMessage());
            }
        });
    }
}
