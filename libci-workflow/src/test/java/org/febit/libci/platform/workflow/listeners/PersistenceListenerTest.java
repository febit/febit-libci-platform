/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.listeners;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Nested;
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
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.StageStateChangedEvent;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.repository.StageRepo;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.PipelineStore;
import org.febit.libci.platform.workflow.store.StageStore;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PersistenceListenerTest {

    @Mock
    private PipelineRepo pipelineRepo;
    @Mock
    private StageRepo stageRepo;
    @Mock
    private JobAttemptRepo attemptRepo;

    @InjectMocks
    private PersistenceListener listener;

    private static PipelineState pipeline(PipelineStatus status) {
        return PipelineState.builder().status(status).stageCount(1).stageIid(1).initiatedAt(Instant.EPOCH).build();
    }

    private static StageState stage(StageStatus status) {
        return StageState.builder().status(status).fate(StageFate.FINE).initiatedAt(Instant.EPOCH).build();
    }

    private static JobState job(JobAttemptStatus status) {
        return JobState.builder()
                .jobId(1L).stageIid(1).jobIid(1).attempt(1).status(status).retryMax(0)
                .dependencies(List.of()).dependents(List.of())
                .when(RunWhen.ON_SUCCESS).initiatedAt(Instant.EPOCH)
                .build();
    }

    private static Message cdcMessage(String rule, String key, String value, String prev, long rev) {
        var change = new CdcChange(rule, CdcChange.Kind.PUT, null, null, null, key, value, prev, null, rev, null, null);
        return new Message(JacksonUtils.toJsonString(change).getBytes(StandardCharsets.UTF_8));
    }

    @Nested
    class Handle {

        @Test
        void handlePipeline_patchWithSystemScope() {
            var stub = PipelineStub.of(1L);
            var state = pipeline(PipelineStatus.RUNNING);
            listener.handle(PipelineStateChangedEvent.of(stub, state, pipeline(PipelineStatus.CREATED), 7L));
            verify(pipelineRepo).patch(eq(stub), eq(state), anyLong());
        }

        @Test
        void handlePipeline_trueResult_logsPersisted() {
            when(pipelineRepo.patch(any(), any(), anyLong())).thenReturn(Boolean.TRUE);
            var stub = PipelineStub.of(1L);
            var state = pipeline(PipelineStatus.RUNNING);
            listener.handle(PipelineStateChangedEvent.of(stub, state, pipeline(PipelineStatus.CREATED), 7L));
            verify(pipelineRepo).patch(eq(stub), eq(state), anyLong());
        }

        @Test
        void handleStage_patchWithSystemScope() {
            var stub = new StageStub(1L, 1);
            var state = stage(StageStatus.RUNNING);
            listener.handle(StageStateChangedEvent.of(stub, state, stage(StageStatus.WAITING), 7L));
            verify(stageRepo).patch(eq(stub), eq(state), anyLong());
        }

        @Test
        void handleJob_patchWithSystemScope() {
            var stub = JobStub.of(1L, 1, 1);
            var state = job(JobAttemptStatus.RUNNING);
            listener.handle(JobStateChangedEvent.of(stub, state, job(JobAttemptStatus.SCHEDULED), 7L));
            verify(attemptRepo).patch(eq(state), anyLong());
        }
    }

    @Nested
    class OnMessage {

        @Test
        void on_pipelineEvent_persistsViaRepo() {
            var stub = PipelineStub.of(1L);
            var state = pipeline(PipelineStatus.RUNNING);
            var prev = pipeline(PipelineStatus.CREATED);
            listener.on(cdcMessage(CdcConst.Rules.PIPELINES,
                    PipelineStore.CODEC.key().encode(stub).toString(StandardCharsets.UTF_8),
                    PipelineStore.CODEC.value().encode(state).toString(StandardCharsets.UTF_8),
                    PipelineStore.CODEC.value().encode(prev).toString(StandardCharsets.UTF_8), 7L));
            verify(pipelineRepo).patch(eq(stub), eq(state), anyLong());
        }

        @Test
        void on_stageEvent_persistsViaRepo() {
            var stub = new StageStub(1L, 1);
            var state = stage(StageStatus.RUNNING);
            var prev = stage(StageStatus.WAITING);
            listener.on(cdcMessage(CdcConst.Rules.STAGES,
                    StageStore.CODEC.key().encode(stub).toString(StandardCharsets.UTF_8),
                    StageStore.CODEC.value().encode(state).toString(StandardCharsets.UTF_8),
                    StageStore.CODEC.value().encode(prev).toString(StandardCharsets.UTF_8), 7L));
            verify(stageRepo).patch(eq(stub), eq(state), anyLong());
        }

        @Test
        void on_jobEvent_persistsViaRepo() {
            var stub = JobStub.of(1L, 1, 1);
            var state = job(JobAttemptStatus.RUNNING);
            var prev = job(JobAttemptStatus.SCHEDULED);
            listener.on(cdcMessage(CdcConst.Rules.JOBS,
                    JobStore.CODEC.key().encode(stub).toString(StandardCharsets.UTF_8),
                    JobStore.CODEC.value().encode(state).toString(StandardCharsets.UTF_8),
                    JobStore.CODEC.value().encode(prev).toString(StandardCharsets.UTF_8), 7L));
            verify(attemptRepo).patch(eq(state), anyLong());
        }

        @Test
        void on_emptyBody_dropped() {
            assertDoesNotThrow(() -> listener.on(new Message(new byte[0])));
            verify(pipelineRepo, never()).patch(any(), any(), anyLong());
            verify(stageRepo, never()).patch(any(), any(), anyLong());
            verify(attemptRepo, never()).patch(any(), anyLong());
        }
    }
}
