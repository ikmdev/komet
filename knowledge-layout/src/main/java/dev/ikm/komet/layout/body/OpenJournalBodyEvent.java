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

import dev.ikm.tinkar.events.Evt;
import dev.ikm.tinkar.events.EvtType;

/**
 * A journal-topic gesture asking for a new journal whose whole working area is one
 * {@linkplain KlJournalBody body}. The journal the gesture is published on becomes the new journal's
 * partner: the journal where the windows opened from the body are placed. The publisher never sees
 * either journal's controller, as with the other {@code Make*WindowEvent} gestures.
 */
public class OpenJournalBodyEvent extends Evt {

    /** Open a new journal that shows the named provider's body. */
    public static final EvtType<OpenJournalBodyEvent> OPEN = new EvtType<>(Evt.ANY, "OPEN_JOURNAL_BODY");

    private final String providerClassName;
    private final String journalName;
    private final String argument;

    /**
     * Constructs the gesture.
     *
     * @param source            the publishing object
     * @param providerClassName the {@link KlJournalBodyProvider} implementation class name
     * @param journalName       the new journal's name, such as the document's
     * @param argument          what the body is to show, in the provider's own terms
     */
    public OpenJournalBodyEvent(Object source, String providerClassName, String journalName, String argument) {
        super(source, OPEN);
        this.providerClassName = providerClassName;
        this.journalName = journalName;
        this.argument = argument;
    }

    /** @return the {@link KlJournalBodyProvider} implementation class name */
    public String getProviderClassName() {
        return providerClassName;
    }

    /** @return the new journal's name */
    public String getJournalName() {
        return journalName;
    }

    /** @return what the body is to show, in the provider's own terms */
    public String getArgument() {
        return argument;
    }
}
