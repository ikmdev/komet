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
package dev.ikm.komet.preferences;

import java.util.HashMap;
import java.util.Map;
import java.util.prefs.AbstractPreferences;

/**
 * Preferences kept in memory only, and written nowhere: a tree of them is seen by the JVM that made it and by no
 * other. A test keeps its settings here. The user preferences are one store for every JVM of the user, which macOS
 * writes whole, so two builds that run a test at once would each read, or lose, what the other wrote there.
 */
public final class MemoryPreferences extends AbstractPreferences {

    private final MemoryPreferences parentNode;
    private final Map<String, String> values = new HashMap<>();
    private final Map<String, MemoryPreferences> children = new HashMap<>();

    /**
     * Makes the root of a new tree, with nothing in it.
     */
    public MemoryPreferences() {
        this(null, "");
    }

    private MemoryPreferences(MemoryPreferences parentNode, String name) {
        super(parentNode, name);
        this.parentNode = parentNode;
    }

    /**
     * Makes a new tree, with nothing in it.
     *
     * @return the root of the tree
     */
    public static KometPreferences root() {
        return new PreferencesWrapper(new MemoryPreferences());
    }

    @Override
    protected void putSpi(String key, String value) {
        values.put(key, value);
    }

    @Override
    protected String getSpi(String key) {
        return values.get(key);
    }

    @Override
    protected void removeSpi(String key) {
        values.remove(key);
    }

    @Override
    protected void removeNodeSpi() {
        parentNode.children.remove(name());
    }

    @Override
    protected String[] keysSpi() {
        return values.keySet().toArray(String[]::new);
    }

    @Override
    protected String[] childrenNamesSpi() {
        return children.keySet().toArray(String[]::new);
    }

    @Override
    protected AbstractPreferences childSpi(String name) {
        return children.computeIfAbsent(name, child -> new MemoryPreferences(this, child));
    }

    @Override
    protected void syncSpi() {
        // nothing is written, so there is nothing to read back
    }

    @Override
    protected void flushSpi() {
        // nothing is written
    }
}
