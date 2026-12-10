/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.listeners;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
import org.febit.libci.platform.workflow.contract.CdcConst;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.StageStateChangedEvent;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.lifecycle.LifecycleAdvanceHelper;
import org.febit.libci.platform.workflow.lifecycle.PipelineLifecycle;
import org.febit.libci.platform.workflow.lifecycle.StageLifecycle;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.PipelineStore;
import org.febit.libci.platform.workflow.store.StageStore;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class LifecycleListenerTest {

    @Mock
    private PipelineLifecycle pipelineLifecycle;
    @Mock
    private StageLifecycle stageLifecycle;
    @Mock
    private LifecycleAdvanceHelper advanceHelper;

    @InjectMocks
    private LifecycleListener listener;

    private static StageState stage(StageStatus status) {
        return StageState.builder().status(status).fate(StageFate.FINE).initiatedAt(Instant.EPOCH).build();
    }

    private static JobState job(JobAttemptStatus status) {
        return JobState.builder()
                .jobId(1L).stageIid(1).jobIid(1).attempt(1).status(status).retryMax(0)
                .dependencies(List.of()).dependents(List.of())
                .when(RunWhen.ON_SUCCESS)
                .initiatedAt(Instant.EPOCH)
                .build();
    }

    private static PipelineState pipeline(PipelineStatus status) {
        return PipelineState.builder().status(status).stageCount(1).stageIid(1).initiatedAt(Instant.EPOCH).build();
    }

    private static Message cdcMessage(String rule, String key, String value, String prev, long rev) {
        var change = new CdcChange(rule, CdcChange.Kind.PUT, null, null, null, key, value, prev, null, rev, null, null);
        return new Message(JacksonUtils.toJsonString(change).getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void stage_prevNull_noAdvance() {
        listener.handle(StageStateChangedEvent.of(new StageStub(1L, 1), stage(StageStatus.SUCCESS), null, 1L));
        verify(advanceHelper, never()).debounce(any(), any());
    }

    @Test
    void stage_nonTerminal_noAdvance() {
        listener.handle(StageStateChangedEvent.of(
                new StageStub(1L, 1), stage(StageStatus.RUNNING), stage(StageStatus.WAITING), 1L));
        verify(advanceHelper, never()).debounce(any(), any());
    }

    @Test
    void stage_terminal_advancesPipeline() {
        listener.handle(StageStateChangedEvent.of(
                new StageStub(1L, 1), stage(StageStatus.SUCCESS), stage(StageStatus.RUNNING), 1L));
        verify(advanceHelper).debounce(any(), any());
    }

    @Test
    void job_prevNull_noAdvance() {
        listener.handle(JobStateChangedEvent.of(JobStub.of(1L, 1, 1), job(JobAttemptStatus.SUCCESS), null, 1L));
        verify(advanceHelper, never()).debounce(any(), any());
    }

    @Test
    void job_nonTerminal_noAdvance() {
        listener.handle(JobStateChangedEvent.of(
                JobStub.of(1L, 1, 1), job(JobAttemptStatus.RUNNING), job(JobAttemptStatus.SCHEDULED), 1L));
        verify(advanceHelper, never()).debounce(any(), any());
    }

    @Test
    void job_terminal_advancesStage() {
        listener.handle(JobStateChangedEvent.of(
                JobStub.of(1L, 1, 1), job(JobAttemptStatus.SUCCESS), job(JobAttemptStatus.RUNNING), 1L));
        verify(advanceHelper).debounce(any(), any());
    }

    @Test
    void on_stageTerminalEvent_debouncesPipeline() {
        var stub = new StageStub(1L, 1);
        var state = stage(StageStatus.SUCCESS);
        var prev = stage(StageStatus.RUNNING);
        listener.on(cdcMessage(CdcConst.Rules.STAGES,
                StageStore.CODEC.key().encode(stub).toString(StandardCharsets.UTF_8),
                StageStore.CODEC.value().encode(state).toString(StandardCharsets.UTF_8),
                StageStore.CODEC.value().encode(prev).toString(StandardCharsets.UTF_8), 7L));
        verify(advanceHelper).debounce(any(), any());
    }

    @Test
    void on_jobTerminalEvent_debouncesStage() {
        var stub = JobStub.of(1L, 1, 1);
        var state = job(JobAttemptStatus.SUCCESS);
        var prev = job(JobAttemptStatus.RUNNING);
        listener.on(cdcMessage(CdcConst.Rules.JOBS,
                JobStore.CODEC.key().encode(stub).toString(StandardCharsets.UTF_8),
                JobStore.CODEC.value().encode(state).toString(StandardCharsets.UTF_8),
                JobStore.CODEC.value().encode(prev).toString(StandardCharsets.UTF_8), 7L));
        verify(advanceHelper).debounce(any(), any());
    }

    @Test
    void on_emptyBody_dropped() {
        assertDoesNotThrow(() -> listener.on(new Message(new byte[0])));
        verify(advanceHelper, never()).debounce(any(), any());
    }

    @Test
    void on_pipelineEvent_unsupported_default() {
        var stub = PipelineStub.of(1L);
        var state = pipeline(PipelineStatus.SUCCESS);
        var prev = pipeline(PipelineStatus.RUNNING);
        listener.on(cdcMessage(CdcConst.Rules.PIPELINES,
                PipelineStore.CODEC.key().encode(stub).toString(StandardCharsets.UTF_8),
                PipelineStore.CODEC.value().encode(state).toString(StandardCharsets.UTF_8),
                PipelineStore.CODEC.value().encode(prev).toString(StandardCharsets.UTF_8), 7L));
        verify(advanceHelper, never()).debounce(any(), any());
    }
}
