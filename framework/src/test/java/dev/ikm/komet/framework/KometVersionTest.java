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
package dev.ikm.komet.framework;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a plugin reads of the Komet it runs in, which the application publishes as it starts. */
class KometVersionTest {

    @AfterEach
    void forget() {
        KometVersion.publish(null);
    }

    @Test
    void nothingIsKnownUntilTheApplicationSaysWhichKometItIs() {
        KometVersion.publish(null);
        assertFalse(KometVersion.current().known());
        assertEquals("", KometVersion.current().version());
        assertEquals("", KometVersion.current().builtAt());
    }

    @Test
    void whatTheApplicationPublishesIsWhatAPluginReads() {
        KometVersion.publish(new KometVersion(" 26.1204.1821 ", "2026-12-04 18:21 UTC"));
        assertTrue(KometVersion.current().known());
        assertEquals("26.1204.1821", KometVersion.current().version());
        assertEquals("2026-12-04 18:21 UTC", KometVersion.current().builtAt());
    }

    @Test
    void aKometWithNoVersionRecordedIsNotKnown() {
        KometVersion.publish(new KometVersion(null, null));
        assertFalse(KometVersion.current().known());
        assertEquals("", KometVersion.current().builtAt());
    }
}
