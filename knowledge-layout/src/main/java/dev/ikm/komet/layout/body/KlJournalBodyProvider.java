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

import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.layout.context.KlContext;
import dev.ikm.komet.preferences.KometPreferences;

import java.util.UUID;

/**
 * Discovery SPI for a {@linkplain KlJournalBody journal body}. A plugin provides one with a
 * {@code provides KlJournalBodyProvider with …} clause. A journal records its provider by class name, so
 * the same body comes back when the journal is opened again.
 */
public interface KlJournalBodyProvider {

    /**
     * Makes the body for one journal, restoring what the body saved under the host's preferences node when
     * the journal has shown it before.
     *
     * @param host the journal the body is for
     * @return the body
     */
    KlJournalBody create(Host host);

    /**
     * The journal a body is made for.
     *
     * @param preferences    the node the body keeps its state under, this journal's alone
     * @param viewProperties the journal's view
     * @param parentContext  the journal's coordinate context, which the body's own context is a child of
     * @param journalTopic   the journal's event topic
     * @param argument       what the body is to show when it is first made, in the provider's own terms
     *                       (a document's file, for one); {@code null} when the body restores what it showed
     */
    record Host(KometPreferences preferences, ViewProperties viewProperties, KlContext parentContext,
                UUID journalTopic, String argument) {
    }
}
