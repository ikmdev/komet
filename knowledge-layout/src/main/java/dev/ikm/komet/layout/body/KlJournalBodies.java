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
package dev.ikm.komet.layout.body;

import dev.ikm.tinkar.common.service.PluggableService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

/** The journal bodies plugins provide; here so the {@code uses} clause is this module's, as for the trays. */
public final class KlJournalBodies {

    private static final Logger LOG = LoggerFactory.getLogger(KlJournalBodies.class);

    private KlJournalBodies() {
    }

    /**
     * Finds the provider a journal recorded.
     *
     * @param providerClassName the provider's class name
     * @return the provider, or empty when no plugin provides it now
     */
    public static Optional<KlJournalBodyProvider> provider(String providerClassName) {
        try {
            for (KlJournalBodyProvider provider : PluggableService.load(KlJournalBodyProvider.class)) {
                if (provider.getClass().getName().equals(providerClassName)) {
                    return Optional.of(provider);
                }
            }
        } catch (RuntimeException e) {
            LOG.warn("Could not load the journal bodies", e);
        }
        return Optional.empty();
    }
}
