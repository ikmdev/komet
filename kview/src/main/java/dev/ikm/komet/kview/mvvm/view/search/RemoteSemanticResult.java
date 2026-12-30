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

import dev.ikm.komet.framework.search.HighlightedSegments;
import dev.ikm.tinkar.common.service.RemoteConceptSearchService.GroupedResult;
import dev.ikm.tinkar.common.service.RemoteConceptSearchService.SortOption;
import dev.ikm.tinkar.common.util.text.NaturalOrder;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * A matched semantic found by a search that a server answered, as the results list shows it when
 * sorted by matched description. The server's ids stand for the components, which need not be in this
 * session's store yet.
 *
 * @param componentIds    the UUIDs of the concept or pattern the semantic belongs to
 * @param componentActive whether that concept or pattern is active
 * @param semanticIds     the UUIDs of the matched semantic; empty when the server did not send them
 * @param highlightedText the matched text, its matched words marked
 * @param score           how well it matched
 */
public record RemoteSemanticResult(List<UUID> componentIds, boolean componentActive, List<UUID> semanticIds,
                                   String highlightedText, float score) {

    /**
     * Lists each matched semantic of the server's results on its own.
     *
     * <p>Taken from the grouped results: the server's flat ones do not say which semantic matched.
     *
     * @param groups what the server found, by component
     * @param sort   {@link SortOption#SEMANTIC_ALPHA} to sort by text; otherwise by score
     * @return the matched semantics, sorted
     */
    public static List<RemoteSemanticResult> of(List<GroupedResult> groups, SortOption sort) {
        Comparator<RemoteSemanticResult> order = sort == SortOption.SEMANTIC_ALPHA
                ? (a, b) -> NaturalOrder.compareStrings(a.text(), b.text())
                : (a, b) -> Float.compare(b.score(), a.score());
        return groups.stream()
                .flatMap(group -> group.matchingSemantics().stream().map(match -> new RemoteSemanticResult(
                        uuids(group.publicId()), group.active(), uuids(match.publicId()),
                        match.highlightedText(), match.score())))
                .sorted(order)
                .toList();
    }

    private static List<UUID> uuids(List<String> publicId) {
        return publicId.stream().map(UUID::fromString).toList();
    }

    /** The matched text on one line, with no word marked. */
    String text() {
        return HighlightedSegments.stripMarkup(highlightedText).replaceAll("\\s+", " ");
    }
}
