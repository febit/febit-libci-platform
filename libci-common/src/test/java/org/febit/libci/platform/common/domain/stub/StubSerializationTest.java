/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.stub;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import static org.febit.common.test.jsonpath.JsonPathAssert.assertJsonPath;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Stubs are really parsed by {@code JacksonUtils}: a field name drifting from the serialization contract silently drops
 * data.
 */
class StubSerializationTest {

    @Test
    void jobAttemptStub_roundTripAndDerive() {
        var stub = new JobAttemptStub(7L, 2, 3, 1);

        assertEquals(7L, stub.pipelineId());
        assertEquals(2, stub.stageIid());
        assertEquals(3, stub.jobIid());
        assertEquals(1, stub.attempt());
        assertEquals(new PipelineStub(7L), stub.pipeline());
        assertEquals(new StageStub(7L, 2), stub.stage());
        assertEquals(new JobStub(7L, 2, 3), stub.job());

        assertJsonPath(JacksonUtils.toNamedMap(stub))
                .isEqualTo("$.pipelineId", 7L)
                .isEqualTo("$.stageIid", 2)
                .isEqualTo("$.jobIid", 3)
                .isEqualTo("$.attempt", 1);
    }

    @Test
    void relationStub_depJobIidBinding() {
        var stub = new RelationStub(7L, 3, 5);

        assertEquals(7L, stub.pipelineId());
        assertEquals(3, stub.jobIid());
        assertEquals(5, stub.depJobIid());

        assertJsonPath(JacksonUtils.toNamedMap(stub))
                .isEqualTo("$.depJobIid", 5);
    }

    @Test
    void runnerStub_roundTrip() {
        var stub = new RunnerStub(9L);

        assertEquals(9L, stub.id());

        assertJsonPath(JacksonUtils.toNamedMap(stub))
                .isEqualTo("$.id", 9L);
    }
}
