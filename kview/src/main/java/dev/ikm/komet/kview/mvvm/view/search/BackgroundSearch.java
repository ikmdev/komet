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

import dev.ikm.tinkar.common.alert.AlertObject;
import dev.ikm.tinkar.common.alert.AlertStreams;
import javafx.application.Platform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.UncheckedIOException;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Runs searches that a server answers off the JavaFX Application Thread, so a server that is slow or
 * away does not freeze the window. Only the latest search counts: the outcome of one that a newer
 * search or {@link #cancel()} overtook is dropped. Used from the JavaFX Application Thread only, where
 * the outcomes are given too.
 */
public final class BackgroundSearch {

    private static final Logger LOG = LoggerFactory.getLogger(BackgroundSearch.class);

    public static final String UNREACHABLE = "Can’t reach the server. Try again when it’s back.";
    public static final String FAILED = "The search failed. See Warnings and Errors.";

    private int latest;

    /**
     * @param query     what is searched for, to name the search if it fails
     * @param search    asks the server, on a background thread
     * @param onResults given what it found
     * @param onFailure given what to tell the user when it failed
     */
    public <T> void run(String query, Supplier<T> search, Consumer<T> onResults, Consumer<String> onFailure) {
        int number = ++latest;
        Thread.ofVirtual().name("search").start(() -> {
            Runnable outcome;
            try {
                T results = search.get();
                outcome = () -> onResults.accept(results);
            } catch (RuntimeException e) {
                String told = report(query, e);
                outcome = () -> onFailure.accept(told);
            }
            Runnable latestOutcome = outcome;
            Platform.runLater(() -> {
                if (number == latest) {
                    latestOutcome.run();
                }
            });
        });
    }

    /**
     * Lists a failed search in Warnings and Errors.
     *
     * @param query   what was searched for
     * @param failure why the search failed
     * @return what to tell the user where the results would be
     */
    public static String report(String query, Exception failure) {
        if (failure instanceof UncheckedIOException) {
            LOG.warn("The search got no answer: {}", failure.getMessage());
            list("Server not answering", "The search for “" + query + "” could not reach the server.");
            return UNREACHABLE;
        }
        LOG.error("The search for {} failed", query, failure);
        list("Search failed", "The search for “" + query + "” failed: "
                + (failure.getMessage() == null ? failure.toString() : failure.getMessage()));
        return FAILED;
    }

    /** Lists a failure in Warnings and Errors: an advisory, which opens no dialog. */
    private static void list(String title, String description) {
        AlertStreams.getRoot().dispatch(AlertObject.makeAdvisory(title, description));
    }

    /** Drops the outcome of a search that is still running. */
    public void cancel() {
        latest++;
    }
}
