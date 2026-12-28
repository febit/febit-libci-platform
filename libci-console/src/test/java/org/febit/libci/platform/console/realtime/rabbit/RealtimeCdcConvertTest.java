/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.rabbit;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;

import org.febit.libci.platform.common.domain.cdc.CdcChange;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.console.realtime.model.state.JobStateEvent;
import org.febit.libci.platform.console.realtime.model.state.PipelineStateEvent;
import org.febit.libci.platform.console.realtime.model.state.StageStateEvent;
import org.febit.libci.platform.workflow.contract.CdcConst;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.Result;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.store.Keys;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

class RealtimeCdcConvertTest {

    private static final Instant STARTED_AT = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant COMPLETED_AT = Instant.parse("2026-01-01T00:01:00Z");

    private static Message message(String rule, CdcChange.Kind kind, String key, String value, long revision) {
        var change = new CdcChange(rule, kind, null, null, null, key, value, null, null, revision, null, null);
        return new Message(JacksonUtils.toJsonString(change).getBytes(StandardCharsets.UTF_8));
    }

    private static Message message(String rule, String key, Object state, long revision) {
        return message(rule, CdcChange.Kind.PUT, key, JacksonUtils.toJsonString(state), revision);
    }

    private static Message deleteMessage(String rule, String key, Object prev, long revision) {
        var change = new CdcChange(
                rule, CdcChange.Kind.DELETE, null, null, null, key,
                null, JacksonUtils.toJsonString(prev), null, revision, null, null
        );
        return new Message(JacksonUtils.toJsonString(change).getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void pipelinePutYieldsPipelineStateEvent() {
        var stub = PipelineStub.of(7L);
        var state = PipelineState.builder()
                .status(PipelineStatus.RUNNING)
                .stageCount(3)
                .stageIid(2)
                .initiatedAt(STARTED_AT)
                .startedAt(STARTED_AT)
                .build();

        var event = RealtimeCdcConvert.toEvent(message(
                CdcConst.Rules.PIPELINES,
                Keys.Schemas.PIPELINE.format(stub),
                state,
                12L
        ));

        var e = assertInstanceOf(PipelineStateEvent.class, event);
        assertEquals(7L, e.pipelineId());
        assertEquals(PipelineStatus.RUNNING, e.status());
        assertEquals(12L, e.revision());
        assertEquals(STARTED_AT, e.startedAt());
        assertNull(e.completedAt());
    }

    @Test
    void stagePutYieldsStageStateEvent() {
        var stub = StageStub.of(PipelineStub.of(7L), 2);
        var state = StageState.builder()
                .status(StageStatus.SUCCESS)
                .fate(StageFate.FINE)
                .initiatedAt(STARTED_AT)
                .startedAt(STARTED_AT)
                .completedAt(COMPLETED_AT)
                .build();

        var event = RealtimeCdcConvert.toEvent(message(
                CdcConst.Rules.STAGES,
                Keys.Schemas.STAGE.format(stub),
                state,
                13L
        ));

        var e = assertInstanceOf(StageStateEvent.class, event);
        assertEquals(7L, e.pipelineId());
        assertEquals(2, e.iid());
        assertEquals(StageStatus.SUCCESS, e.status());
        assertEquals(13L, e.revision());
    }

    @Test
    void jobPutYieldsJobStateEvent() {
        var stub = JobStub.of(7L, 2, 3);
        var state = JobState.builder()
                .jobId(7L)
                .stageIid(2)
                .jobIid(3)
                .attempt(1)
                .status(JobAttemptStatus.FAILED)
                .retryMax(0)
                .dependencies(List.of())
                .dependents(List.of())
                .when(RunWhen.ON_SUCCESS)
                .initiatedAt(STARTED_AT)
                .startedAt(STARTED_AT)
                .completedAt(COMPLETED_AT)
                .result(Result.builder()
                        .exitCode(1)
                        .failureReason("boom")
                        .build())
                .build();

        var event = RealtimeCdcConvert.toEvent(message(
                CdcConst.Rules.JOBS,
                Keys.Schemas.JOB.format(stub),
                state,
                14L
        ));

        var e = assertInstanceOf(JobStateEvent.class, event);
        assertEquals(7L, e.pipelineId());
        assertEquals(2, e.stageIid());
        assertEquals(3, e.iid());
        assertEquals(1, e.attempt());
        assertEquals(JobAttemptStatus.FAILED, e.status());
        assertEquals(1, e.exitCode());
        assertEquals("boom", e.failureReason());
        assertEquals(14L, e.revision());
    }

    @Test
    void deleteYieldsNull() {
        var stub = PipelineStub.of(7L);
        assertNull(RealtimeCdcConvert.toEvent(message(
                CdcConst.Rules.PIPELINES,
                CdcChange.Kind.DELETE,
                Keys.Schemas.PIPELINE.format(stub),
                null,
                15L
        )));
    }

    @Test
    void jobRemovedYieldsNull() {
        var stub = JobStub.of(7L, 2, 3);
        var prev = JobState.builder()
                .jobId(7L)
                .stageIid(2)
                .jobIid(3)
                .attempt(1)
                .status(JobAttemptStatus.SCHEDULED)
                .retryMax(0)
                .dependencies(List.of())
                .dependents(List.of())
                .when(RunWhen.ON_SUCCESS)
                .initiatedAt(STARTED_AT)
                .scheduledAt(STARTED_AT)
                .build();

        assertNull(RealtimeCdcConvert.toEvent(deleteMessage(
                CdcConst.Rules.JOBS,
                Keys.Schemas.JOB.format(stub),
                prev,
                19L
        )));
    }

    @Test
    void heartbeatRuleYieldsNull() {
        var stub = PipelineStub.of(7L);
        assertNull(RealtimeCdcConvert.toEvent(message(
                CdcConst.Rules.RUNNERS,
                CdcChange.Kind.DELETE,
                Keys.Schemas.PIPELINE.format(stub),
                null,
                16L
        )));
    }

    @Test
    void unknownRuleYieldsNull() {
        assertNull(RealtimeCdcConvert.toEvent(message(
                "unknown_rule", CdcChange.Kind.PUT, "/whatever", "{}", 17L
        )));
    }

    @Test
    void unparsableBodyYieldsNull() {
        var message = new Message("{not-json".getBytes(StandardCharsets.UTF_8));
        assertNull(RealtimeCdcConvert.toEvent(message));
    }

    @Test
    void keyRuleMismatchYieldsNull() {
        var state = PipelineState.builder()
                .status(PipelineStatus.RUNNING)
                .stageCount(1)
                .stageIid(0)
                .initiatedAt(STARTED_AT)
                .build();
        assertNull(RealtimeCdcConvert.toEvent(message(
                CdcConst.Rules.PIPELINES,
                "/some/other/key",
                state,
                18L
        )));
    }
}
