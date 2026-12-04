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

/**
 * Which Komet is running: the version the application was built as, and when it was built.
 * The application says so once, as it starts ({@link #publish(KometVersion)}); a plugin reads
 * it here ({@link #current()}), since a plugin cannot read the application's own module.
 *
 * <p>A Komet started from a development tree may have recorded neither: both are then blank,
 * and {@link #known()} answers {@code false}.
 *
 * @param version the application's version, such as {@code 26.1204.1821}; blank when none was recorded
 * @param builtAt when the application was built, such as {@code 2026-12-04 18:21 UTC}; blank when not recorded
 */
public record KometVersion(String version, String builtAt) {

    private static volatile KometVersion current = new KometVersion("", "");

    /**
     * Makes a version; a {@code null} part is taken as blank.
     *
     * @param version the application's version
     * @param builtAt when the application was built
     */
    public KometVersion {
        version = version == null ? "" : version.strip();
        builtAt = builtAt == null ? "" : builtAt.strip();
    }

    /**
     * Records which Komet is running, for {@link #current()} to answer. The application calls
     * this once as it starts.
     *
     * @param running the Komet that is running; {@code null} records that nothing is known
     */
    public static void publish(KometVersion running) {
        current = running == null ? new KometVersion("", "") : running;
    }

    /**
     * Which Komet is running.
     *
     * @return what the application published as it started; blank parts until it has, never {@code null}
     */
    public static KometVersion current() {
        return current;
    }

    /**
     * Whether the application recorded a version.
     *
     * @return {@code true} when {@link #version()} is not blank
     */
    public boolean known() {
        return !version.isBlank();
    }
}
