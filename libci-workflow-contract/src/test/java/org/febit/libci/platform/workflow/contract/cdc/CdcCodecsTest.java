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
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.contract.CdcConst;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateRemovedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.StageStateChangedEvent;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.store.Keys;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

class CdcCodecsTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private static CdcChange change(
            String rule,
            CdcChange.Kind kind,
            String key,
            @Nullable Object value,
            @Nullable Object prev,
            @Nullable Long revision
    ) {
        return new CdcChange(
                rule, kind, null, null, null, key,
                value == null ? null : JacksonUtils.toJsonString(value),
                prev == null ? null : JacksonUtils.toJsonString(prev),
                null, revision, null, null
        );
    }

    private static JobState jobState(long jobId, JobAttemptStatus status) {
        return JobState.builder()
                .jobId(jobId)
                .stageIid(1)
                .jobIid((int) jobId)
                .attempt(1)
                .status(status)
                .retryMax(0)
                .dependencies(List.of())
                .dependents(List.of())
                .when(RunWhen.ALWAYS)
                .initiatedAt(NOW)
                .scheduledAt(status == JobAttemptStatus.SCHEDULED ? NOW : null)
                .build();
    }

    @Test
    void pipelinePutEmitsStateChanged() {
        var stub = PipelineStub.of(1L);
        var state = PipelineState.builder()
                .status(PipelineStatus.RUNNING)
                .stageCount(2)
                .stageIid(1)
                .initiatedAt(NOW)
                .build();

        var event = assertInstanceOf(PipelineStateChangedEvent.class, CdcCodecs.PIPELINE.decode(
                change(CdcConst.Rules.PIPELINES, CdcChange.Kind.PUT,
                        Keys.Schemas.PIPELINE.format(stub), state, null, 7L)
        ));
        assertEquals(stub, event.pipeline());
        assertEquals(PipelineStatus.RUNNING, event.state().status());
        assertNull(event.prev());
        assertEquals(7L, event.revision());
    }

    @Test
    void pipelineDeleteYieldsNull() {
        var stub = PipelineStub.of(1L);
        assertNull(CdcCodecs.PIPELINE.decode(
                change(CdcConst.Rules.PIPELINES, CdcChange.Kind.DELETE,
                        Keys.Schemas.PIPELINE.format(stub), null, null, 7L)
        ));
    }

    @Test
    void stagePutEmitsStateChanged() {
        var stub = StageStub.of(PipelineStub.of(1L), 2);
        var state = StageState.builder()
                .status(StageStatus.SUCCESS)
                .fate(StageFate.FINE)
                .initiatedAt(NOW)
                .build();

        var event = assertInstanceOf(StageStateChangedEvent.class, CdcCodecs.STAGE.decode(
                change(CdcConst.Rules.STAGES, CdcChange.Kind.PUT,
                        Keys.Schemas.STAGE.format(stub), state, null, 8L)
        ));
        assertEquals(stub, event.stage());
        assertEquals(StageStatus.SUCCESS, event.state().status());
        assertEquals(8L, event.revision());
    }

    @Test
    void jobPutEmitsStateChanged() {
        var stub = JobStub.of(1L, 2, 3);
        var next = jobState(9L, JobAttemptStatus.SCHEDULED);

        var event = assertInstanceOf(JobStateChangedEvent.class, CdcCodecs.JOB.decode(
                change(CdcConst.Rules.JOBS, CdcChange.Kind.PUT,
                        Keys.Schemas.JOB.format(stub), next, null, 7L)
        ));
        assertEquals(stub, event.job());
        assertEquals(9L, event.state().jobId());
        assertNull(event.prev());
        assertEquals(7L, event.revision());
    }

    @Test
    void jobDeleteWithPrevEmitsRemoved() {
        var stub = JobStub.of(1L, 2, 3);
        var prev = jobState(9L, JobAttemptStatus.SCHEDULED);

        var event = assertInstanceOf(JobStateRemovedEvent.class, CdcCodecs.JOB.decode(
                change(CdcConst.Rules.JOBS, CdcChange.Kind.DELETE,
                        Keys.Schemas.JOB.format(stub), null, prev, 8L)
        ));
        assertEquals(stub, event.job());
        assertEquals(9L, event.state().jobId());
        assertEquals(8L, event.revision());
    }

    @Test
    void deleteWithoutPrevYieldsNull() {
        var stub = JobStub.of(1L, 2, 3);
        assertNull(CdcCodecs.JOB.decode(
                change(CdcConst.Rules.JOBS, CdcChange.Kind.DELETE,
                        Keys.Schemas.JOB.format(stub), null, null, 8L)
                ));
    }

    @Test
    void ruleMismatchYieldsNull() {
        var stub = JobStub.of(1L, 2, 3);
        assertNull(CdcCodecs.JOB.decode(
                change(CdcConst.Rules.STAGES, CdcChange.Kind.PUT,
                        Keys.Schemas.JOB.format(stub), jobState(9L, JobAttemptStatus.SCHEDULED), null, 7L)
        ));
    }

    @Test
    void heartbeatKeyYieldsNull() {
        var stub = JobStub.of(1L, 2, 3);
        assertNull(CdcCodecs.JOB.decode(
                change(CdcConst.Rules.JOBS, CdcChange.Kind.DELETE,
                        Keys.Schemas.JOB_HEARTBEAT.format(stub), null, null, 7L)
        ));
    }

    @Test
    void missingRevisionYieldsNull() {
        var stub = JobStub.of(1L, 2, 3);
        assertNull(CdcCodecs.JOB.decode(
                change(CdcConst.Rules.JOBS, CdcChange.Kind.PUT,
                        Keys.Schemas.JOB.format(stub), jobState(9L, JobAttemptStatus.SCHEDULED), null, null)
        ));
    }

    @Test
    void unparsableValueYieldsNull() {
        var stub = JobStub.of(1L, 2, 3);
        var change = new CdcChange(
                CdcConst.Rules.JOBS, CdcChange.Kind.PUT, null, null, null,
                Keys.Schemas.JOB.format(stub),
                "{not-json", null, null, 7L, null, null
        );
        assertNull(CdcCodecs.JOB.decode(change));
    }

    @Test
    void nullChangeYieldsNull() {
        assertNull(CdcCodecs.JOB.decode(null));
    }
}
