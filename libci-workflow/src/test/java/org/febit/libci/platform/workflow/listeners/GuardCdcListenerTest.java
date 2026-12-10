/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.listeners;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.febit.common.rabbit.delay.DelayQueuePublishException;
import org.febit.common.rabbit.delay.RabbitDelayQueue;
import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.tabletest.junit.TableTest;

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
import org.febit.libci.platform.workflow.component.GuardMetrics;
import org.febit.libci.platform.workflow.config.guard.GuardDelayProps;
import org.febit.libci.platform.workflow.config.guard.GuardReconcileProps;
import org.febit.libci.platform.workflow.contract.CdcConst;
import org.febit.libci.platform.workflow.contract.cdc.event.JobHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.RunnerHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.guard.GuardConst;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.PipelineStore;
import org.febit.libci.platform.workflow.store.StageStore;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GuardCdcListenerTest {

    private static final String STUCK_PIPELINE = GuardConst.RoutingKeys.STUCK_PIPELINE;
    private static final String STUCK_JOB = GuardConst.RoutingKeys.STUCK_JOB;
    private static final String STUCK_DELAYED_JOB = GuardConst.RoutingKeys.STUCK_DELAYED_JOB;
    private static final String STUCK_RUNNER = GuardConst.RoutingKeys.STUCK_RUNNER;
    private static final String CLEANUP = GuardConst.RoutingKeys.CLEANUP;
    private static final String ORPHAN = GuardConst.RoutingKeys.ORPHAN;

    @Spy
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    @Spy
    private final GuardReconcileProps reconcileProps =
            new GuardReconcileProps(Duration.ofMinutes(5), Duration.ofMinutes(3));
    @Spy
    private final GuardDelayProps delayProps = new GuardDelayProps(
            Duration.ofMinutes(1),
            Duration.ofHours(1),
            Duration.ofMinutes(10),
            Duration.ofHours(1),
            Duration.ofMinutes(1),
            Duration.ofMinutes(1),
            Duration.ofMinutes(30),
            Duration.ofDays(2),
            Duration.ofMinutes(5),
            Duration.ofSeconds(30)
    );
    @Spy
    private final GuardMetrics metrics = new GuardMetrics(registry);

    @Mock
    private RabbitDelayQueue delayQueue;
    @Mock
    private JobStore jobStore;

    @InjectMocks
    private GuardCdcListener listener;

    private static PipelineState pipeline(PipelineStatus status) {
        return PipelineState.builder()
                .status(status).stageCount(1).stageIid(1)
                .initiatedAt(Instant.EPOCH)
                .build();
    }

    private static JobState job(JobAttemptStatus status, Instant delayedUntil) {
        var b = JobState.builder()
                .jobId(1L).stageIid(1).jobIid(1).attempt(1).status(status).retryMax(0)
                .dependencies(List.of()).dependents(List.of())
                .when(RunWhen.ON_SUCCESS)
                .initiatedAt(Instant.EPOCH);
        if (delayedUntil != null) {
            b.delayedUntil(delayedUntil);
        }
        return b.build();
    }

    private static Message cdcMessage(String rule, String key, String value, String prev, long rev) {
        var change = new CdcChange(rule, CdcChange.Kind.PUT, null, null, null, key, value, prev, null, rev, null, null);
        return new Message(JacksonUtils.toJsonString(change).getBytes(StandardCharsets.UTF_8));
    }

    private static StageState stage(StageStatus status) {
        return StageState.builder().status(status).fate(StageFate.FINE).initiatedAt(Instant.EPOCH).build();
    }

    @Test
    void publishError_recordsDelayErrorMetric() {
        doThrow(new DelayQueuePublishException("boom"))
                .when(delayQueue).offer(anyString(), anyString(), any());

        assertThrows(
                DelayQueuePublishException.class,
                () -> listener.armPipeline(PipelineStateChangedEvent.of(
                        PipelineStub.of(1L), pipeline(PipelineStatus.SUCCESS), null, 1L))
        );

        var error = registry.find("guard.delay.error").counter();
        assertNotNull(error);
        assertEquals(1, error.count());
    }

    @Test
    void on_pipelineEvent_armsGuard() {
        var stub = PipelineStub.of(1L);
        var state = pipeline(PipelineStatus.SUCCESS);
        listener.on(cdcMessage(CdcConst.Rules.PIPELINES,
                PipelineStore.CODEC.key().encode(stub).toString(StandardCharsets.UTF_8),
                PipelineStore.CODEC.value().encode(state).toString(StandardCharsets.UTF_8),
                null, 7L));
        verify(delayQueue).offer(eq(CLEANUP), anyString(), eq(Duration.ofMinutes(30)));
    }

    @Test
    void on_publishError_rethrowsForDlx() {
        doThrow(new DelayQueuePublishException("boom"))
                .when(delayQueue).offer(anyString(), anyString(), any());
        var message = cdcMessage(
                CdcConst.Rules.PIPELINES,
                PipelineStore.CODEC.key().encode(PipelineStub.of(1L)).toString(StandardCharsets.UTF_8),
                PipelineStore.CODEC.value()
                        .encode(pipeline(PipelineStatus.SUCCESS))
                        .toString(StandardCharsets.UTF_8),
                null, 7L
        );

        assertThrows(DelayQueuePublishException.class, () -> listener.on(message));
    }

    @Test
    void on_jobEvent_armsGuard() {
        var stub = JobStub.of(1L, 1, 1);
        var state = job(JobAttemptStatus.RUNNING, null);
        listener.on(cdcMessage(CdcConst.Rules.JOBS,
                JobStore.CODEC.key().encode(stub).toString(StandardCharsets.UTF_8),
                JobStore.CODEC.value().encode(state).toString(StandardCharsets.UTF_8),
                null, 7L));
        verify(delayQueue).offer(eq(STUCK_JOB), anyString(), eq(Duration.ofHours(1)));
    }

    @Test
    void on_emptyBody_dropped() {
        assertDoesNotThrow(() -> listener.on(new Message(new byte[0])));
        verify(delayQueue, never()).offer(anyString(), anyString(), any());
    }

    @Test
    void on_stageEvent_unsupported_default() {
        var stub = new StageStub(1L, 1);
        var state = stage(StageStatus.SUCCESS);
        listener.on(cdcMessage(CdcConst.Rules.STAGES,
                StageStore.CODEC.key().encode(stub).toString(StandardCharsets.UTF_8),
                StageStore.CODEC.value().encode(state).toString(StandardCharsets.UTF_8),
                null, 7L));
        verify(delayQueue, never()).offer(anyString(), anyString(), any());
    }

    @Test
    void delayedJob_noDelayedUntil_noArming() {
        listener.armJob(JobStateChangedEvent.of(
                JobStub.of(1L, 1, 1), job(JobAttemptStatus.DELAYED, null), null, 1L));
        verify(delayQueue, never()).offer(eq(STUCK_DELAYED_JOB), anyString(), any());
    }

    @Test
    void delayedJob_pastDelayedUntil_usesStuckDelay() {
        listener.armJob(JobStateChangedEvent.of(
                JobStub.of(1L, 1, 1), job(JobAttemptStatus.DELAYED, Instant.now().minusSeconds(10)), null, 1L));
        verify(delayQueue).offer(eq(STUCK_DELAYED_JOB), anyString(), eq(Duration.ofSeconds(30)));
    }

    @Test
    void armJob_publishError_recordsDelayErrorMetric() {
        doThrow(new DelayQueuePublishException("boom"))
                .when(delayQueue).offer(anyString(), anyString(), any());

        assertThrows(
                DelayQueuePublishException.class,
                () -> listener.armJob(JobStateChangedEvent.of(
                        JobStub.of(1L, 1, 1), job(JobAttemptStatus.RUNNING, null), null, 1L))
        );

        var error = registry.find("guard.delay.error").counter();
        assertNotNull(error);
        assertEquals(1, error.count());
    }

    @Nested
    class Pipeline {

        @TableTest("""
                Scenario              | status          | expectStuck | expectOrphan | expectCleanup
                created arms both     | CREATED         | 5           | 5            |
                running arms both     | RUNNING         | 1           | 5            |
                canceling arms both   | CANCELING       | 1           | 5            |
                retry resetting stuck | RETRY_RESETTING | 3           |              |
                success cleanup only  | SUCCESS         |             |              | 30
                failed cleanup only   | FAILED          |             |              | 2880
                canceled cleanup only | CANCELED        |             |              | 2880
                """)
        void armsDelaysByStatus(PipelineStatus status, Integer expectStuck, Integer expectOrphan,
                                Integer expectCleanup) {
            listener.armPipeline(PipelineStateChangedEvent.of(PipelineStub.of(1L), pipeline(status), null, 1L));

            assertArmed(STUCK_PIPELINE, expectStuck);
            assertArmed(ORPHAN, expectOrphan);
            assertArmed(CLEANUP, expectCleanup);
        }

        private void assertArmed(String routingKey, Integer expectMinutes) {
            if (expectMinutes == null) {
                verify(delayQueue, never()).offer(eq(routingKey), anyString(), any());
                return;
            }
            verify(delayQueue).offer(eq(routingKey), anyString(), eq(Duration.ofMinutes(expectMinutes)));
        }
    }

    @Nested
    class Job {
        @Test
        void delayed_armsDelayedJob() {
            listener.armJob(JobStateChangedEvent.of(
                    JobStub.of(1L, 1, 1), job(JobAttemptStatus.DELAYED, Instant.now().plusSeconds(10)), null, 1L));
            verify(delayQueue).offer(eq(STUCK_DELAYED_JOB), anyString(), any());
            verify(delayQueue, never()).offer(eq(STUCK_JOB), anyString(), any());
        }

        @Test
        void running_armsStuckJob() {
            listener.armJob(JobStateChangedEvent.of(JobStub.of(1L, 1, 1), job(JobAttemptStatus.RUNNING, null), null, 1L));
            verify(delayQueue).offer(eq(STUCK_JOB), anyString(), eq(Duration.ofHours(1)));
        }

        @Test
        void scheduled_armsStuckJob() {
            listener.armJob(JobStateChangedEvent.of(JobStub.of(1L, 1, 1), job(JobAttemptStatus.SCHEDULED, null), null, 1L));
            verify(delayQueue).offer(eq(STUCK_JOB), anyString(), eq(Duration.ofHours(1)));
        }

        @Test
        void canceling_armsStuckJobWithCancelingDelay() {
            listener.armJob(JobStateChangedEvent.of(JobStub.of(1L, 1, 1), job(JobAttemptStatus.CANCELING, null), null, 1L));
            verify(delayQueue).offer(eq(STUCK_JOB), anyString(), eq(Duration.ofMinutes(10)));
        }

        @Test
        void success_noStuckArming() {
            listener.armJob(JobStateChangedEvent.of(JobStub.of(1L, 1, 1), job(JobAttemptStatus.SUCCESS, null), null, 1L));
            verify(delayQueue, never()).offer(eq(STUCK_JOB), anyString(), any());
        }
    }

    @Nested
    class Heartbeat {
        @Test
        void jobHeartbeat_running_armsStuckJob() {
            var rec = new JobStateRecord(JobStub.of(1L, 1, 1), job(JobAttemptStatus.RUNNING, null), 1L);
            when(jobStore.find(any(JobStub.class))).thenReturn(rec);

            listener.armJobHeartbeat(JobHeartbeatLostEvent.of(JobStub.of(1L, 1, 1)));
            verify(delayQueue).offer(eq(STUCK_JOB), anyString(), eq(Duration.ofMinutes(1)));
        }

        @Test
        void jobHeartbeat_nonRunning_noArming() {
            var rec = new JobStateRecord(JobStub.of(1L, 1, 1), job(JobAttemptStatus.SUCCESS, null), 1L);
            when(jobStore.find(any(JobStub.class))).thenReturn(rec);

            listener.armJobHeartbeat(JobHeartbeatLostEvent.of(JobStub.of(1L, 1, 1)));
            verify(delayQueue, never()).offer(anyString(), anyString(), any());
        }

        @Test
        void jobHeartbeat_missing_noArming() {
            when(jobStore.find(any(JobStub.class))).thenReturn(null);

            listener.armJobHeartbeat(JobHeartbeatLostEvent.of(JobStub.of(1L, 1, 1)));
            verify(delayQueue, never()).offer(anyString(), anyString(), any());
        }

        @Test
        void runnerHeartbeat_armsStuckRunner() {
            listener.armRunnerHeartbeat(RunnerHeartbeatLostEvent.of(RunnerStub.of(1L)));
            verify(delayQueue).offer(eq(STUCK_RUNNER), anyString(), eq(Duration.ofMinutes(1)));
        }
    }
}
