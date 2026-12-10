/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.model.state;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stage.StageStatus;

import java.time.Instant;

import static org.febit.common.test.jsonpath.JsonPathAssert.assertJsonPath;

class RealtimeStateSerializationTest {

    private static final Instant STARTED = Instant.parse("2026-12-08T10:11:12Z");
    private static final Instant COMPLETED = Instant.parse("2026-12-08T10:12:13Z");

    @Test
    void pipelineWireFields() {
        var event = PipelineStateEvent.builder()
                .pipelineId(7L)
                .status(PipelineStatus.RUNNING)
                .revision(9L)
                .startedAt(STARTED)
                .completedAt(COMPLETED)
                .build();

        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.pipelineId", 7L)
                .isEqualTo("$.status", "running")
                .isEqualTo("$.revision", 9L)
                .isEqualTo("$.startedAt", "2026-12-08T10:11:12Z")
                .isEqualTo("$.completedAt", "2026-12-08T10:12:13Z");
    }

    @Test
    void stageWireFields() {
        var event = StageStateEvent.builder()
                .pipelineId(7L)
                .iid(2)
                .status(StageStatus.SUCCESS)
                .startedAt(STARTED)
                .completedAt(COMPLETED)
                .revision(9L)
                .build();

        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.pipelineId", 7L)
                .isEqualTo("$.iid", 2)
                .isEqualTo("$.status", "success")
                .isEqualTo("$.startedAt", "2026-12-08T10:11:12Z")
                .isEqualTo("$.completedAt", "2026-12-08T10:12:13Z")
                .isEqualTo("$.revision", 9L);
    }

    @Test
    void jobWireFields() {
        var event = JobStateEvent.builder()
                .pipelineId(7L)
                .iid(3)
                .stageIid(2)
                .attempt(4)
                .status(JobAttemptStatus.FAILED)
                .runnerId(11L)
                .startedAt(STARTED)
                .completedAt(COMPLETED)
                .exitCode(1)
                .failureReason("boom")
                .revision(9L)
                .build();

        assertJsonPath(JacksonUtils.toNamedMap(event))
                .isEqualTo("$.pipelineId", 7L)
                .isEqualTo("$.iid", 3)
                .isEqualTo("$.stageIid", 2)
                .isEqualTo("$.attempt", 4)
                .isEqualTo("$.status", "failed")
                .isEqualTo("$.runnerId", 11L)
                .isEqualTo("$.startedAt", "2026-12-08T10:11:12Z")
                .isEqualTo("$.completedAt", "2026-12-08T10:12:13Z")
                .isEqualTo("$.exitCode", 1)
                .isEqualTo("$.failureReason", "boom")
                .isEqualTo("$.revision", 9L);
    }
}
