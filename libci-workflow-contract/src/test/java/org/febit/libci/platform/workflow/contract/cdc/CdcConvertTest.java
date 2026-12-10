/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.cdc;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.cdc.CdcChange;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.contract.CdcConst;
import org.febit.libci.platform.workflow.contract.cdc.event.JobHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateRemovedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.RunnerHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.StageStateChangedEvent;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.store.Keys;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

class CdcConvertTest {

    private static CdcChange change(String rule, CdcChange.Kind kind, String key, String value) {
        return change(rule, kind, key, value, 1L);
    }

    private static CdcChange change(String rule, CdcChange.Kind kind, String key, String value, long revision) {
        return new CdcChange(rule, kind, rule, key, null, key, value, null, null, revision, null, null);
    }

    private static CdcChange change(
            String rule, CdcChange.Kind kind, String key,
            String value, String prev, long revision
    ) {
        return new CdcChange(rule, kind, rule, key, null, key, value, prev, null, revision, null, null);
    }

    @Test
    void nullChangeYieldsNull() {
        assertNull(CdcConvert.toEvent((CdcChange) null));
    }

    @Test
    void unknownRuleYieldsNull() {
        assertNull(CdcConvert.toEvent(change("unknown_rule", CdcChange.Kind.PUT, "k", "v")));
    }

    @Test
    void missingRuleYieldsNull() {
        assertNull(CdcConvert.toEvent(change(null, CdcChange.Kind.PUT, "k", "v")));
    }

    @Test
    void pipelinePutEmitsStateChanged() {
        var stub = PipelineStub.of(1L);
        var state = PipelineState.builder()
                .status(PipelineStatus.RUNNING)
                .stageCount(3)
                .stageIid(2)
                .initiatedAt(Instant.now())
                .build();
        var c = change(CdcConst.Rules.PIPELINES, CdcChange.Kind.PUT,
                Keys.Schemas.PIPELINE.format(stub),
                JacksonUtils.toJsonString(state),
                7L);
        var ev = assertInstanceOf(PipelineStateChangedEvent.class, CdcConvert.toEvent(c));
        assertEquals(1L, ev.pipeline().pipelineId());
        assertEquals(7L, ev.revision());
        assertEquals(PipelineStatus.RUNNING, ev.state().status());
        assertNull(ev.prev());
    }

    @Test
    void jobPutEmitsStateChanged() {
        var stub = JobStub.of(1L, 2, 3);
        var state = JobState.builder()
                .jobId(1L)
                .stageIid(2)
                .jobIid(3)
                .attempt(1)
                .status(JobAttemptStatus.CREATED)
                .retryMax(0)
                .dependencies(List.of())
                .dependents(List.of())
                .when(RunWhen.ON_SUCCESS)
                .initiatedAt(Instant.now())
                .build();
        var c = change(CdcConst.Rules.JOBS, CdcChange.Kind.PUT,
                Keys.Schemas.JOB.format(stub),
                JacksonUtils.toJsonString(state),
                7L);
        var event = assertInstanceOf(JobStateChangedEvent.class, CdcConvert.toEvent(c));
        assertEquals(3, event.job().jobIid());
    }

    @Test
    void stagePutEmitsStateChanged() {
        var stub = StageStub.of(PipelineStub.of(1L), 2);
        var state = StageState.builder()
                .status(StageStatus.WAITING)
                .fate(StageFate.FINE)
                .initiatedAt(Instant.now())
                .build();
        var c = change(CdcConst.Rules.STAGES, CdcChange.Kind.PUT,
                Keys.Schemas.STAGE.format(stub),
                JacksonUtils.toJsonString(state),
                7L);
        var event = assertInstanceOf(StageStateChangedEvent.class, CdcConvert.toEvent(c));
        assertEquals(2, event.stage().stageIid());
    }

    @Test
    void runnerDeleteHeartbeatEmitsLost() {
        var stub = RunnerStub.of(1L);
        var c = change(CdcConst.Rules.RUNNERS, CdcChange.Kind.DELETE,
                Keys.Schemas.RUNNER_HEARTBEAT.format(stub), null, 7L);
        var event = assertInstanceOf(RunnerHeartbeatLostEvent.class, CdcConvert.toEvent(c));
        assertEquals(1L, event.runner().id());
    }

    @Test
    void runnerPutYieldsNull() {
        var stub = RunnerStub.of(1L);
        var c = change(CdcConst.Rules.RUNNERS, CdcChange.Kind.PUT,
                Keys.Schemas.RUNNER_HEARTBEAT.format(stub), null, 7L);
        assertNull(CdcConvert.toEvent(c));
    }

    @Test
    void jobDeleteHeartbeatEmitsLost() {
        var stub = JobStub.of(1L, 2, 3);
        var c = change(CdcConst.Rules.JOBS, CdcChange.Kind.DELETE,
                Keys.Schemas.JOB_HEARTBEAT.format(stub), null, 7L);
        var event = assertInstanceOf(JobHeartbeatLostEvent.class, CdcConvert.toEvent(c));
        assertEquals(3, event.job().jobIid());
    }

    @Test
    void malformedBodyYieldsNull() {
        assertNull(CdcConvert.toEvent("{not-json".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void malformedValueYieldsNull() {
        var c = change(CdcConst.Rules.PIPELINES, CdcChange.Kind.PUT,
                Keys.Schemas.PIPELINE.format(PipelineStub.of(1L)), "not-json", 7L);
        assertNull(CdcConvert.toEvent(c));
    }

    @Test
    void messageBodyParsedThenConverted() {
        var stub = PipelineStub.of(1L);
        var state = PipelineState.builder()
                .status(PipelineStatus.RUNNING)
                .stageCount(1)
                .stageIid(1)
                .initiatedAt(Instant.now())
                .build();
        var c = change(CdcConst.Rules.PIPELINES, CdcChange.Kind.PUT,
                Keys.Schemas.PIPELINE.format(stub),
                JacksonUtils.toJsonString(state),
                7L);
        var body = JacksonUtils.json().stringify(c).getBytes(StandardCharsets.UTF_8);
        var event = CdcConvert.toEvent(body);
        assertInstanceOf(PipelineStateChangedEvent.class, event);
    }

    @Test
    void pipelineDeleteYieldsNull() {
        var stub = PipelineStub.of(1L);
        var c = change(CdcConst.Rules.PIPELINES, CdcChange.Kind.DELETE,
                Keys.Schemas.PIPELINE.format(stub), null, 7L);
        assertNull(CdcConvert.toEvent(c));
    }

    @Test
    void stageDeleteYieldsNull() {
        var stub = StageStub.of(PipelineStub.of(1L), 2);
        var c = change(CdcConst.Rules.STAGES, CdcChange.Kind.DELETE,
                Keys.Schemas.STAGE.format(stub), null, 7L);
        assertNull(CdcConvert.toEvent(c));
    }

    @Test
    void jobDeleteNonHeartbeatKeyYieldsNull() {
        var stub = JobStub.of(1L, 2, 3);
        var c = change(CdcConst.Rules.JOBS, CdcChange.Kind.DELETE,
                Keys.Schemas.JOB.format(stub), null, 7L);
        assertNull(CdcConvert.toEvent(c));
    }

    @Test
    void jobHeartbeatPutYieldsNull() {
        // Heartbeat renewal is a PUT: not a lost heartbeat, and no state event either.
        var stub = JobStub.of(1L, 2, 3);
        var c = change(CdcConst.Rules.JOBS, CdcChange.Kind.PUT,
                Keys.Schemas.JOB_HEARTBEAT.format(stub), "{}", 7L);
        assertNull(CdcConvert.toEvent(c));
    }

    @Test
    void jobPutWithUnparsableValueYieldsNull() {
        // A PUT must carry a decodable state; a broken value is not a key deletion.
        var stub = JobStub.of(1L, 2, 3);
        var prev = JobState.builder()
                .jobId(1L)
                .stageIid(2)
                .jobIid(3)
                .attempt(1)
                .status(JobAttemptStatus.SCHEDULED)
                .retryMax(0)
                .dependencies(List.of())
                .dependents(List.of())
                .when(RunWhen.ON_SUCCESS)
                .initiatedAt(Instant.now())
                .scheduledAt(Instant.now())
                .build();
        var c = change(CdcConst.Rules.JOBS, CdcChange.Kind.PUT,
                Keys.Schemas.JOB.format(stub), "{not-json",
                JacksonUtils.toJsonString(prev), 7L);
        assertNull(CdcConvert.toEvent(c));
    }

    @Test
    void jobStateKeyDeleteEmitsRemoved() {
        var stub = JobStub.of(1L, 2, 3);
        var prev = JobState.builder()
                .jobId(1L)
                .stageIid(2)
                .jobIid(3)
                .attempt(1)
                .status(JobAttemptStatus.SCHEDULED)
                .retryMax(0)
                .dependencies(List.of())
                .dependents(List.of())
                .when(RunWhen.ON_SUCCESS)
                .initiatedAt(Instant.now())
                .scheduledAt(Instant.now())
                .build();
        var c = change(CdcConst.Rules.JOBS, CdcChange.Kind.DELETE,
                Keys.Schemas.JOB.format(stub), null,
                JacksonUtils.toJsonString(prev), 7L);
        var event = assertInstanceOf(JobStateRemovedEvent.class, CdcConvert.toEvent(c));
        assertEquals(1L, event.state().jobId());
    }

    @Test
    void runnerDeleteNonHeartbeatKeyYieldsNull() {
        var c = change(CdcConst.Rules.RUNNERS, CdcChange.Kind.DELETE,
                "runner/state/1", null, 7L);
        assertNull(CdcConvert.toEvent(c));
    }

    @Test
    void pipelinePutNullValueYieldsNull() {
        var stub = PipelineStub.of(1L);
        var c = change(CdcConst.Rules.PIPELINES, CdcChange.Kind.PUT,
                Keys.Schemas.PIPELINE.format(stub), null, 7L);
        assertNull(CdcConvert.toEvent(c));
    }

    @Test
    void pipelinePutEmptyKeyYieldsNull() {
        var c = change(CdcConst.Rules.PIPELINES, CdcChange.Kind.PUT, "", "{}", 7L);
        assertNull(CdcConvert.toEvent(c));
    }
}
