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
package dev.ikm.komet.framework.temp;

import java.util.Map;
import java.util.LinkedHashMap;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableMap;
import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;
import dev.ikm.tinkar.common.id.PublicIdStringKey;
import dev.ikm.tinkar.coordinate.PathService;
import dev.ikm.tinkar.coordinate.stamp.StampPathImmutable;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculator;
import dev.ikm.tinkar.terms.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;
import java.util.TreeMap;

public class FxGet {
    private static final Logger LOG = LoggerFactory.getLogger(FxGet.class);

    private static ObservableList<ImmutableList<PatternFacade>> NAVIGATION_OPTIONS = FXCollections.observableArrayList();
    private static ObservableMap<PublicIdStringKey, StampPathImmutable> PATHS = FXCollections.observableMap(new TreeMap<>());

    static {
        NAVIGATION_OPTIONS.addAll(
                Lists.immutable.of(KernelPattern.INFERRED_NAVIGATION_PATTERN),
                Lists.immutable.of(KernelPattern.STATED_NAVIGATION_PATTERN));
    }

    public static Collection<? extends ConceptFacade> allowedLanguages() {
        return Lists.immutable.of(KernelConcept.ENGLISH_LANGUAGE, KernelConcept.SPANISH_LANGUAGE).castToList();
    }

    public static ImmutableList<ImmutableList<? extends ConceptFacade>> allowedDescriptionTypeOrder() {

        return Lists.immutable.of(
                Lists.immutable.of(KernelConcept.REGULAR_NAME_DESCRIPTION_TYPE, KernelConcept.FULLY_QUALIFIED_NAME_DESCRIPTION_TYPE),
                Lists.immutable.of(KernelConcept.FULLY_QUALIFIED_NAME_DESCRIPTION_TYPE, KernelConcept.REGULAR_NAME_DESCRIPTION_TYPE));
    }

    public static ImmutableList<ImmutableList<? extends PatternFacade>> allowedDialectTypeOrder() {
        return Lists.immutable.of(
                Lists.immutable.of(KernelPattern.US_DIALECT_PATTERN, KernelPattern.GB_DIALECT_PATTERN),
                Lists.immutable.of(KernelPattern.GB_DIALECT_PATTERN, KernelPattern.US_DIALECT_PATTERN));
    }

    public static ObservableList<ImmutableList<PatternFacade>> navigationOptions() {
        return NAVIGATION_OPTIONS;
    }

    /**
     * The stamp paths, keyed by path concept and name.
     *
     * <p>On the JavaFX application thread this is the shared map, which the navigators listen to.
     * Elsewhere (a menu built by a background task, say) it is a copy the caller may read: the
     * shared map is filled and changed only on the JavaFX thread, since filling it there wakes its
     * listeners, which rebuild views that only that thread may touch.</p>
     *
     * @param viewCalculator the view calculator that names the paths
     * @return the paths
     */
    public static ObservableMap<PublicIdStringKey, StampPathImmutable> pathCoordinates(ViewCalculator viewCalculator) {
        if (Platform.isFxApplicationThread()) {
            if (PATHS.isEmpty()) {
                //TODO add commit listener, and update when new semantic or a commit.
                PATHS.putAll(paths(viewCalculator));
            }
            return PATHS;
        }
        Map<PublicIdStringKey, StampPathImmutable> paths = paths(viewCalculator);
        Platform.runLater(() -> {
            if (PATHS.isEmpty()) {
                PATHS.putAll(paths);
            }
        });
        return FXCollections.unmodifiableObservableMap(FXCollections.observableMap(paths));
    }

    private static Map<PublicIdStringKey, StampPathImmutable> paths(ViewCalculator viewCalculator) {
        Map<PublicIdStringKey, StampPathImmutable> paths = new LinkedHashMap<>();
        PathService.get().getPaths().forEach(stampPathImmutable -> {
            String pathDescription = viewCalculator.getPreferredDescriptionTextOrNid(stampPathImmutable.pathConceptNid());
            PublicIdStringKey pathKey = new PublicIdStringKey(stampPathImmutable.pathConcept().publicId(), pathDescription);
            paths.put(pathKey, stampPathImmutable);
        });
        return paths;
    }

}
