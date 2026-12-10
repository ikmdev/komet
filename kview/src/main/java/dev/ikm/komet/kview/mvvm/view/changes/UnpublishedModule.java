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
package dev.ikm.komet.kview.mvvm.view.changes;

import dev.ikm.tinkar.entity.boundary.Residence;

import java.util.List;

/**
 * A module heading in the unpublished-changes tree, under the {@link UnpublishedSection section} of
 * its reach: the changes written in the module, grouped under the components they are on. A change
 * is published in the module it is written in ({@link PublishStamps}), so the heading also says
 * where the changes under it go. A document writes in a module of its own, local or shared, so for
 * those reaches the heading is the document's.
 *
 * @param nid       the module's nid; 0 for changes whose module could not be read
 * @param title     the module's name on the journal's view
 * @param residence where the data written in the module resides: its reach, and whether it is saved
 *                  in a file
 * @param groups    the component headings under the module, by title; a component with changes
 *                  written in two modules heads a group under each
 */
public record UnpublishedModule(long nid, String title, Residence residence, List<UnpublishedGroup> groups)
        implements UnpublishedRow {

    public UnpublishedModule {
        groups = List.copyOf(groups);
    }

    @Override
    public List<UnpublishedChange> changes() {
        return groups.stream().flatMap(group -> group.changes().stream()).toList();
    }

    /**
     * @return what the heading's tooltip says: the module's name in full, that its changes are
     *         published in it, and what data it contains
     */
    public String explanation() {
        return title + "\nChanges written in this module are published in it. It contains "
                + residence.data() + ".";
    }
}
