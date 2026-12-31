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

import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.entity.EntityVersion;
import dev.ikm.tinkar.entity.boundary.ModuleResidence;
import dev.ikm.tinkar.entity.boundary.Reach;
import dev.ikm.tinkar.entity.boundary.Residence;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A section of the unpublished-changes tree: the changes of one {@link Reach}, under the modules
 * they are written in. A change's reach is its module's ({@link ModuleResidence}), and a change is
 * published in the module it is written in ({@link PublishStamps}), so the section a change is
 * listed in says who gets it once it is published: every copy of the knowledge base, everyone who
 * syncs it, or this copy alone. Listing the three apart keeps a concept that goes to every copy
 * from being published by a glance at a list that was mostly a document's own local notes.
 *
 * <p>A section also says whether what is published can be taken out of other people's copies again,
 * which is what tells shared from ubiquitous. The word for that is <em>removed</em>, as the help
 * and the commands that do it say (Make Local…, Delete Document…). It is not <em>withdrawn</em> or
 * <em>retracted</em>: in a knowledge base those mark content as no longer in force and keep its
 * record, a Withdrawn version or a retracted annotation, which is all that ubiquitous content can
 * ever have done to it. The section does not say who may remove shared content: anyone who syncs
 * can, and nothing here is kept for an administrator (wording settled by KEC, 2026-12-09).
 *
 * @param reach   the reach of every change in the section
 * @param modules the modules with changes of that reach, by name
 */
public record UnpublishedSection(Reach reach, List<UnpublishedModule> modules) implements UnpublishedRow {

    /**
     * The sections' order in the tray, the widest reach first: what goes furthest cannot be called
     * back, so it is the first thing to read before a Publish all.
     */
    private static final List<Reach> ORDER = List.of(Reach.UBIQUITOUS, Reach.SHARED, Reach.LOCAL);

    public UnpublishedSection {
        modules = List.copyOf(modules);
    }

    /** The reach, as the section's heading names it. */
    @Override
    public String title() {
        return switch (reach) {
            case UBIQUITOUS -> "Ubiquitous";
            case SHARED -> "Shared";
            case LOCAL -> "Local";
        };
    }

    /**
     * @return what the heading says on the lines under the reach: who gets the section's changes
     *         once they are published, and whether they can be removed from other copies afterwards
     */
    public String says() {
        return switch (reach) {
            case UBIQUITOUS -> "Goes to every copy and every release, permanently. It can be retired, never removed.";
            case SHARED -> "Goes to everyone who syncs. It can be removed from their copies later.";
            case LOCAL -> "Stays in this copy.";
        };
    }

    /** @return what the heading's tooltip says of the reach, in full: who gets it, and how it is removed */
    public String explanation() {
        return switch (reach) {
            case UBIQUITOUS -> "Ubiquitous data is in every copy of this knowledge base and in every release of it.\n"
                    + "Once published it is permanent. Content that is no longer wanted is retired:\n"
                    + "a new version makes it inactive, and its record stays. It is never removed.";
            case SHARED -> "Shared data goes to everyone who syncs this knowledge base.\n"
                    + "A release of the knowledge base never contains it.\n"
                    + "It can be removed later, on its document: Make Local… keeps it here and removes it\n"
                    + "for everyone else, and Delete Document… removes it for everyone.";
            case LOCAL -> "Local data stays in this copy of the knowledge base.\n"
                    + "It never syncs.";
        };
    }

    /** @return the component headings of the section's modules, in the tree's order */
    public List<UnpublishedGroup> groups() {
        return modules.stream().flatMap(module -> module.groups().stream()).toList();
    }

    @Override
    public List<UnpublishedChange> changes() {
        return modules.stream().flatMap(module -> module.changes().stream()).toList();
    }

    /**
     * Sections the changes by reach: each change under the module it is written in
     * ({@link #moduleOf}), each module under the section of its reach, and a module's changes
     * grouped under the components they are on ({@link UnpublishedGroup#groupsOf}). A section with
     * no changes is left out. A component with changes written in two modules, such as a concept of
     * the knowledge base that a document gave a name of its own, heads a group under each module,
     * with the changes written there. Every change is in exactly one section, once.
     *
     * @param changes    the changes, in any order
     * @param calculator the view the module names and the group titles are read on
     * @return the sections that have changes, ubiquitous first, then shared, then local
     */
    public static List<UnpublishedSection> sectionsOf(List<UnpublishedChange> changes, ViewCalculator calculator) {
        Map<Long, List<UnpublishedChange>> byModule = new LinkedHashMap<>();
        for (UnpublishedChange change : changes) {
            byModule.computeIfAbsent(moduleOf(change), _ -> new ArrayList<>()).add(change);
        }
        Map<Reach, List<UnpublishedModule>> byReach = new EnumMap<>(Reach.class);
        byModule.forEach((moduleNid, written) -> {
            Residence residence = ModuleResidence.resolve(moduleNid).residence();
            String title = moduleNid == 0 ? "No module" : UnpublishedChange.text(moduleNid, "Unnamed module", calculator);
            byReach.computeIfAbsent(residence.reach(), _ -> new ArrayList<>()).add(
                    new UnpublishedModule(moduleNid, title, residence, UnpublishedGroup.groupsOf(written, calculator)));
        });
        List<UnpublishedSection> sections = new ArrayList<>();
        for (Reach reach : ORDER) {
            List<UnpublishedModule> modules = byReach.get(reach);
            if (modules != null) {
                modules.sort(Comparator.comparing(UnpublishedModule::title, String.CASE_INSENSITIVE_ORDER));
                sections.add(new UnpublishedSection(reach, modules));
            }
        }
        return sections;
    }

    /**
     * The module a change is written in, which is the module it is published in: the module of its
     * last unpublished version. Each save of a component replaces its unpublished version, so there
     * is one; were there two in two modules, the later is what the component becomes.
     *
     * @param change the change
     * @return the module's nid; 0 when the component has no version left to read it from, as one
     *         discarded a moment before has none
     */
    public static long moduleOf(UnpublishedChange change) {
        EntityVersion last = null;
        EntityVersion lastUnpublished = null;
        for (EntityVersion version : change.entity().versions()) {
            last = version;
            if (UnpublishedChange.isUnpublished(version)) {
                lastUnpublished = version;
            }
        }
        EntityVersion written = lastUnpublished != null ? lastUnpublished : last;
        return written == null ? 0 : written.stamp().moduleNid();
    }
}
