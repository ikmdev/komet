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

/**
 * What the user reads about the IKE Service that Komet is connected to, in one place. The plugin that
 * makes the connection has its own (komet-grpc-plugin's {@code ServiceMessages}).
 */
public final class ServiceMessages {

    public static final String KEPT = "Changes kept in Komet only, not sent to the IKE Service";
    public static final String PARTLY_KEPT = "Changes published, but some were kept in Komet only";

    /** In the Unpublished changes panel, on what was published but did not get to the service. */
    public static final String NOT_ON_SERVICE = "Not on the IKE Service yet";
    public static final String SOME_NOT_ON_SERVICE = "Some not on the IKE Service yet";
    public static final String NOT_SENT = "Not sent";
    /** The same panel with nothing left to publish, when the service lacks something all the same. */
    public static final String NOTHING_TO_PUBLISH = "Nothing to publish";
    public static final String ONLY_IN_KOMET = "Some changes are in Komet only, not on the IKE Service.";
    public static final String PUBLISHING = "Publishing…";

    public static final String SEARCH_UNREACHABLE = "Unable to reach the IKE Service";
    public static final String SEARCH_FAILED = "The search failed. See Warnings and Errors.";

    private ServiceMessages() {
    }

    /** For Warnings and Errors: a search the service did not answer. */
    public static String searchUnanswered(String query) {
        return "The search for “" + query + "” could not reach the IKE Service.";
    }

    /** What a discard leaves, when some changes are committed and only wait for the service. */
    public static String keptByDiscard(int changes) {
        return (changes == 1 ? "1 change" : changes + " changes") + " not sent to the IKE Service will be kept.";
    }
}
