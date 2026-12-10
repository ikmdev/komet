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

import java.util.List;

/**
 * A row of the unpublished-changes tree. From the top: a {@link UnpublishedSection section} for a
 * reach, a {@link UnpublishedModule module} whose changes have that reach, a
 * {@link UnpublishedGroup component heading} for a component with changes written in that module,
 * and one {@link UnpublishedChange change} under it.
 */
public sealed interface UnpublishedRow
        permits UnpublishedSection, UnpublishedModule, UnpublishedGroup, UnpublishedChange {

    /** The row's main text. */
    String title();

    /**
     * Every change the row stands for, in the tree's order: the changes listed under a section, a
     * module or a component heading, or the one change itself. A row's Publish and Discard act on
     * these.
     *
     * @return the changes
     */
    List<UnpublishedChange> changes();
}
