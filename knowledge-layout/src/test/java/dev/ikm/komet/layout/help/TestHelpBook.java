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
package dev.ikm.komet.layout.help;

/**
 * The test book in {@code src/test/resources/META-INF/komet-help/test-book}, provided as a service the
 * way a plugin provides its help, so {@link KlHelp} finds it.
 */
public final class TestHelpBook extends KlResourceHelpProvider {

    /** Creates the book; called by the service loader. */
    public TestHelpBook() {
        super("test-book", "Test book");
    }
}
