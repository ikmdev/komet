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
package dev.ikm.komet.kview.klfields.test;

import dev.ikm.komet.kview.klfields.KlFieldHelper;
import dev.ikm.komet.terms.KometConcept;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.common.util.uuid.UuidT5Generator;
import dev.ikm.tinkar.coordinate.stamp.StampCoordinateRecord;
import dev.ikm.tinkar.coordinate.stamp.StampPositionRecord;
import dev.ikm.tinkar.coordinate.stamp.StateSet;
import dev.ikm.tinkar.coordinate.stamp.calculator.StampCalculatorWithCache;
import dev.ikm.tinkar.entity.PatternEntityVersion;
import dev.ikm.tinkar.entity.builder.ActiveStamp;
import dev.ikm.tinkar.entity.builder.KnowledgeSet;
import dev.ikm.tinkar.entity.builder.Stamp;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.terms.DefaultsTemplateTerm;
import dev.ikm.tinkar.terms.EntityFacade;
import dev.ikm.tinkar.terms.EntityProxy;
import dev.ikm.tinkar.terms.KernelConcept;
import dev.ikm.tinkar.terms.PatternFacade;
import org.eclipse.collections.api.list.ImmutableList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.UUID;

import static dev.ikm.komet.terms.KometConcept.BLANK_CONCEPT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A pattern's authored default value semantic pre-populates fresh semantics
 * (IKE-Network/ike-issues#1081): when {@code StampCalculator.getDefault(pattern)}
 * resolves one at the view's position, its field values are offered whole and
 * verbatim, in declared order; without one — or when its arity does not match the
 * pattern's field definitions — the per-datatype generated values apply unchanged.
 */
class KlFieldHelperDefaultsTest {

    private static final KnowledgeSet TEST_SET =
            KnowledgeSet.of("6f2c1d84-51b7-4d5a-9c3e-0b8a2e64d901");

    private static final String WITH_DEFAULT_FQN = "Defaulted probe pattern (Test)";
    private static final String ARITY_MISMATCH_FQN = "Arity probe pattern (Test)";
    private static final String NO_DEFAULT_FQN = "Bare probe pattern (Test)";
    private static final String COMPONENT_VALUE_FQN = "Probe component value (Test)";

    private static final String AUTHORED_STRING = "Probe authored default";

    /** The base the set's references resolve to: the kernel and the starter set. */
    private static final File STARTER_DATA = new File("target/data", "ike-starter-set-reasoned-pb.zip");

    @BeforeAll
    static void composeAndWrite() throws Exception {
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("klfield-defaults-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        // Loaded first, so every stamp dimension and field data type the set names resolves.
        assertTrue(STARTER_DATA.exists(), "Starter data must be at " + STARTER_DATA.getAbsolutePath());
        assertTrue(new LoadEntitiesFromProtobufFile(STARTER_DATA).compute().getTotalCount() > 0);

        EntityProxy.Pattern withDefault = TEST_SET.patternRef(WITH_DEFAULT_FQN);
        EntityProxy.Pattern arityMismatch = TEST_SET.patternRef(ARITY_MISMATCH_FQN);
        UUID withDefaultId = UuidT5Generator.singleSemanticUuid(
                withDefault.publicId(), DefaultsTemplateTerm.DEFAULT_VALUE_CONCEPT.publicId());
        UUID arityMismatchId = UuidT5Generator.singleSemanticUuid(
                arityMismatch.publicId(), DefaultsTemplateTerm.DEFAULT_VALUE_CONCEPT.publicId());

        ActiveStamp birth = Stamp.active("2020-01-01T00:00:00Z",
                KernelConcept.USER, KometConcept.DEVELOPMENT_MODULE, KernelConcept.DEVELOPMENT_PATH);
        ActiveStamp defaultsAuthored = Stamp.active("2020-02-01T00:00:00Z", KernelConcept.USER,
                DefaultsTemplateTerm.DEFAULTS_AND_TEMPLATES_MODULE, KernelConcept.DEVELOPMENT_PATH);

        TEST_SET.concept("Defaults and templates module (IkeFoundation)",
                        DefaultsTemplateTerm.DEFAULTS_AND_TEMPLATES_MODULE.publicId())
                .at(birth).synonym("Defaults");
        TEST_SET.concept(COMPONENT_VALUE_FQN).at(birth);
        TEST_SET.concept("Probe meaning (Test)").at(birth);
        TEST_SET.concept("Probe purpose (Test)").at(birth);
        TEST_SET.concept("Probe string field (Test)").at(birth);
        TEST_SET.concept("Probe component field (Test)").at(birth);

        // Two declared fields: a String field then a Component field — the generated
        // fallback for this shape is "" then BLANK_CONCEPT.
        TEST_SET.pattern(WITH_DEFAULT_FQN).at(birth)
                .meaning(TEST_SET.conceptRef("Probe meaning (Test)"))
                .purpose(TEST_SET.conceptRef("Probe purpose (Test)"))
                .field(TEST_SET.conceptRef("Probe string field (Test)"),
                        TEST_SET.conceptRef("Probe purpose (Test)"),
                        KernelConcept.STRING)
                .field(TEST_SET.conceptRef("Probe component field (Test)"),
                        TEST_SET.conceptRef("Probe purpose (Test)"),
                        KernelConcept.COMPONENT_FIELD);
        TEST_SET.pattern(ARITY_MISMATCH_FQN).at(birth)
                .meaning(TEST_SET.conceptRef("Probe meaning (Test)"))
                .purpose(TEST_SET.conceptRef("Probe purpose (Test)"))
                .field(TEST_SET.conceptRef("Probe string field (Test)"),
                        TEST_SET.conceptRef("Probe purpose (Test)"),
                        KernelConcept.STRING)
                .field(TEST_SET.conceptRef("Probe component field (Test)"),
                        TEST_SET.conceptRef("Probe purpose (Test)"),
                        KernelConcept.COMPONENT_FIELD);
        TEST_SET.pattern(NO_DEFAULT_FQN).at(birth)
                .meaning(TEST_SET.conceptRef("Probe meaning (Test)"))
                .purpose(TEST_SET.conceptRef("Probe purpose (Test)"))
                .field(TEST_SET.conceptRef("Probe string field (Test)"),
                        TEST_SET.conceptRef("Probe purpose (Test)"),
                        KernelConcept.STRING);

        TEST_SET.concept("Default value concept (IkeFoundation)",
                        DefaultsTemplateTerm.DEFAULT_VALUE_CONCEPT.publicId())
                .at(birth)
                .at(defaultsAuthored)
                // Complete default for the two-field pattern: values verbatim, declared order.
                .semantic(withDefault, PublicIds.of(withDefaultId),
                        AUTHORED_STRING, TEST_SET.conceptRef(COMPONENT_VALUE_FQN))
                // Malformed default for the arity probe: one value for two fields.
                .semantic(arityMismatch, PublicIds.of(arityMismatchId), AUTHORED_STRING);

        TEST_SET.write();
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    private static StampCalculatorWithCache developmentCalculator() {
        return StampCoordinateRecord.make(StateSet.ACTIVE_AND_INACTIVE,
                StampPositionRecord.make(Long.MAX_VALUE, KernelConcept.DEVELOPMENT_PATH.nid()))
                .stampCalculator();
    }

    private static PatternEntityVersion latestPatternVersion(
            StampCalculatorWithCache calculator, EntityProxy.Pattern pattern) {
        return (PatternEntityVersion) calculator.latest(pattern.nid()).get();
    }

    /** The stored value of a component field may surface as a facade or a nid. */
    private static long nidOf(Object componentValue) {
        if (componentValue instanceof EntityFacade facade) {
            return facade.nid();
        }
        return ((Number) componentValue).longValue();
    }

    @Test
    @DisplayName("An authored default wins whole: every field value, declared order, verbatim")
    void authoredDefaultPrePopulatesEveryField() {
        StampCalculatorWithCache calculator = developmentCalculator();
        EntityProxy.Pattern pattern = TEST_SET.patternRef(WITH_DEFAULT_FQN);

        ImmutableList<Object> values = KlFieldHelper.resolveInitialFieldValues(
                PatternFacade.make(pattern.nid()), calculator,
                latestPatternVersion(calculator, pattern));

        assertEquals(2, values.size());
        assertEquals(AUTHORED_STRING, values.get(0));
        assertEquals(TEST_SET.conceptRef(COMPONENT_VALUE_FQN).nid(), nidOf(values.get(1)));
        assertNotEquals(BLANK_CONCEPT.nid(), nidOf(values.get(1)),
                "the authored component default must displace the silent BLANK_CONCEPT");
    }

    @Test
    @DisplayName("A default whose arity disagrees with the pattern falls back to generated values")
    void arityMismatchFallsBackToGeneratedValues() {
        StampCalculatorWithCache calculator = developmentCalculator();
        EntityProxy.Pattern pattern = TEST_SET.patternRef(ARITY_MISMATCH_FQN);

        ImmutableList<Object> values = KlFieldHelper.resolveInitialFieldValues(
                PatternFacade.make(pattern.nid()), calculator,
                latestPatternVersion(calculator, pattern));

        assertEquals(2, values.size());
        assertEquals("", values.get(0));
        assertEquals(BLANK_CONCEPT.nid(), nidOf(values.get(1)));
    }

    @Test
    @DisplayName("No authored default: behavior unchanged — generated values apply")
    void noDefaultLeavesGeneratedValuesUnchanged() {
        StampCalculatorWithCache calculator = developmentCalculator();
        EntityProxy.Pattern pattern = TEST_SET.patternRef(NO_DEFAULT_FQN);

        ImmutableList<Object> values = KlFieldHelper.resolveInitialFieldValues(
                PatternFacade.make(pattern.nid()), calculator,
                latestPatternVersion(calculator, pattern));

        assertEquals(1, values.size());
        assertEquals("", values.get(0));
    }
}
