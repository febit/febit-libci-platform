/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.guard;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.workflow.LifecycleErrors;
import org.febit.libci.platform.workflow.cleanup.PipelineCleanupService;
import org.febit.libci.platform.workflow.component.GuardMetrics;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.PipelineStore;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.libci.platform.test.mock.GenericMocks.mockResponse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GuardListenerTest {

    @Spy
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    @Spy
    private final GuardMetrics metrics = new GuardMetrics(registry);

    @Mock
    private StuckRecoveryActions actions;
    @Mock
    private JobStore jobStore;
    @Mock
    private PipelineStore pipelineStore;
    @Mock
    private PipelineCleanupService cleanupService;

    @InjectMocks
    private GuardListener listener;

    private static Message msg(String routingKey, String body) {
        var props = new MessageProperties();
        props.setReceivedRoutingKey(routingKey);
        return new Message(body.getBytes(StandardCharsets.UTF_8), props);
    }

    private static Message pipelineMsg(String rk, PipelineStatus status, long rev) {
        return msg(rk, new PipelineStuckSnapshot(PipelineStub.of(1L), status, rev).jsonify());
    }

    private static Message jobMsg(String rk, JobAttemptStatus status, long rev, int attempt) {
        return msg(rk, new JobStuckSnapshot(JobStub.of(1L, 1, 1), status, rev).jsonify());
    }

    private static Message runnerMsg(String rk, long runnerId) {
        return msg(rk, new RunnerStuckSnapshot(runnerId).jsonify());
    }

    private static PipelineStateRecord pipelineRecord(PipelineStatus status, long rev) {
        return new PipelineStateRecord(
                PipelineStub.of(1L),
                PipelineState.builder().status(status).stageCount(1).stageIid(1).initiatedAt(Instant.EPOCH).build(),
                rev);
    }

    private static JobStateRecord jobRecord(JobAttemptStatus status, long rev, int attempt) {
        return new JobStateRecord(
                JobStub.of(1L, 1, 1),
                JobState.builder()
                        .jobId(1L).stageIid(1).jobIid(1).attempt(attempt).status(status).retryMax(0)
                        .dependencies(List.of()).dependents(List.of()).when(RunWhen.ON_SUCCESS)
                        .initiatedAt(Instant.EPOCH)
                        .scheduledAt(null).startedAt(null).completedAt(null).manualConfirmedAt(null)
                        .build(),
                rev);
    }

    private double dCount(String name) {
        var c = registry.find(name).counter();
        return c == null ? 0d : c.count();
    }

    @Nested
    class Routing {
        @Test
        void nullRoutingKey_rejected() {
            assertThrows(IllegalStateException.class, () -> listener.on(msg(null, "")));
            verifyNoInteractions(actions);
        }

        @Test
        void unknownRoutingKey_unknownMetricAndRejected() {
            assertThrows(IllegalStateException.class, () -> listener.on(msg("some.unknown.key", "")));
            assertEquals(1, dCount("guard.delay.unknown"));
            verifyNoInteractions(actions);
        }

        @Test
        void pipeline_emptyBody_malformedAndRejected() {
            assertThrows(
                    IllegalStateException.class,
                    () -> listener.on(msg(GuardConst.RoutingKeys.STUCK_PIPELINE, ""))
            );
            assertEquals(1, dCount("guard.delay.malformed"));
            verifyNoInteractions(actions);
        }

        @Test
        void job_emptyBody_malformedAndRejected() {
            assertThrows(
                    IllegalStateException.class,
                    () -> listener.on(msg(GuardConst.RoutingKeys.STUCK_JOB, ""))
            );
            assertEquals(1, dCount("guard.delay.malformed"));
        }

        @Test
        void delayedJob_emptyBody_malformedAndRejected() {
            assertThrows(
                    IllegalStateException.class,
                    () -> listener.on(msg(GuardConst.RoutingKeys.STUCK_DELAYED_JOB, ""))
            );
            assertEquals(1, dCount("guard.delay.malformed"));
        }

        @Test
        void runner_emptyBody_malformedAndRejected() {
            assertThrows(
                    IllegalStateException.class,
                    () -> listener.on(msg(GuardConst.RoutingKeys.STUCK_RUNNER, ""))
            );
            assertEquals(1, dCount("guard.delay.malformed"));
        }

        @Test
        void cleanup_emptyBody_malformedAndRejected() {
            assertThrows(
                    IllegalStateException.class,
                    () -> listener.on(msg(GuardConst.RoutingKeys.CLEANUP, ""))
            );
            assertEquals(1, dCount("guard.delay.malformed"));
        }

        @Test
        void orphan_emptyBody_malformedAndRejected() {
            assertThrows(
                    IllegalStateException.class,
                    () -> listener.on(msg(GuardConst.RoutingKeys.ORPHAN, ""))
            );
            assertEquals(1, dCount("guard.delay.malformed"));
        }
    }

    @Nested
    class Pipeline {
        @Test
        void notMatch_noOp() {
            when(pipelineStore.find(any(PipelineStub.class))).thenReturn(null);
            listener.on(pipelineMsg(GuardConst.RoutingKeys.STUCK_PIPELINE, PipelineStatus.CREATED, 1L));
            assertEquals(1, dCount("guard.delay.noop"));
            verifyNoInteractions(actions);
        }

        @Test
        void created_acted() {
            when(pipelineStore.find(any(PipelineStub.class))).thenReturn(pipelineRecord(PipelineStatus.CREATED, 1L));
            when(actions.failStaleCreated(any())).thenReturn(true);
            listener.on(pipelineMsg(GuardConst.RoutingKeys.STUCK_PIPELINE, PipelineStatus.CREATED, 1L));
            verify(actions).failStaleCreated(any(PipelineStateRecord.class));
            assertEquals(1, dCount("guard.delay.acted"));
        }

        @Test
        void retryResetting_acted() {
            when(pipelineStore.find(any(PipelineStub.class))).thenReturn(pipelineRecord(PipelineStatus.RETRY_RESETTING, 1L));
            when(actions.failRetryResetting(any())).thenReturn(true);
            listener.on(pipelineMsg(GuardConst.RoutingKeys.STUCK_PIPELINE, PipelineStatus.RETRY_RESETTING, 1L));
            verify(actions).failRetryResetting(any(PipelineStateRecord.class));
            assertEquals(1, dCount("guard.delay.acted"));
        }

        @Test
        void running_advanceSuccess_acted() {
            var resp = mockResponse(PipelineState.class);
            when(resp.isSuccess()).thenReturn(true);
            when(pipelineStore.find(any(PipelineStub.class))).thenReturn(pipelineRecord(PipelineStatus.RUNNING, 1L));
            when(actions.tryAdvance(any(), any())).thenReturn(resp);
            listener.on(pipelineMsg(GuardConst.RoutingKeys.STUCK_PIPELINE, PipelineStatus.RUNNING, 1L));
            verify(actions).tryAdvance(any(PipelineStub.class), any(PipelineStateRecord.class));
            assertEquals(1, dCount("guard.delay.acted"));
        }

        @Test
        void canceling_advanceNotFound_acted() {
            var resp = mockResponse(PipelineState.class);
            when(resp.isSuccess()).thenReturn(false);
            when(resp.isFailedWithStatus(LifecycleErrors.LIFECYCLE_PIPELINE_NOT_FOUND.getStatus())).thenReturn(true);
            when(pipelineStore.find(any(PipelineStub.class))).thenReturn(pipelineRecord(PipelineStatus.CANCELING, 1L));
            when(actions.tryAdvance(any(), any())).thenReturn(resp);
            listener.on(pipelineMsg(GuardConst.RoutingKeys.STUCK_PIPELINE, PipelineStatus.CANCELING, 1L));
            assertEquals(1, dCount("guard.delay.acted"));
        }

        @Test
        void running_advanceFailed_noActedNoNoOp() {
            var resp = mockResponse(PipelineState.class);
            when(resp.isSuccess()).thenReturn(false);
            when(resp.isFailedWithStatus(anyInt())).thenReturn(false);
            when(pipelineStore.find(any(PipelineStub.class))).thenReturn(pipelineRecord(PipelineStatus.RUNNING, 1L));
            when(actions.tryAdvance(any(), any())).thenReturn(resp);
            listener.on(pipelineMsg(GuardConst.RoutingKeys.STUCK_PIPELINE, PipelineStatus.RUNNING, 1L));
            verify(actions).tryAdvance(any(PipelineStub.class), any(PipelineStateRecord.class));
            assertThat(dCount("guard.delay.acted")).isZero();
            assertThat(dCount("guard.delay.noop")).isZero();
        }

        @org.junit.jupiter.params.ParameterizedTest
        @org.junit.jupiter.params.provider.EnumSource(
                value = PipelineStatus.class,
                names = {"SUCCESS", "FAILED", "CANCELED"}
        )
        void terminalOther_noAction(PipelineStatus status) {
            when(pipelineStore.find(any(PipelineStub.class))).thenReturn(pipelineRecord(status, 1L));
            listener.on(pipelineMsg(GuardConst.RoutingKeys.STUCK_PIPELINE, status, 1L));
            verifyNoInteractions(actions);
            assertThat(dCount("guard.delay.acted")).isZero();
            assertThat(dCount("guard.delay.noop")).isZero();
        }
    }

    @Nested
    class Job {
        @Test
        void notMatch_noOp() {
            when(jobStore.find(any(JobStub.class))).thenReturn(null);
            listener.on(jobMsg(GuardConst.RoutingKeys.STUCK_JOB, JobAttemptStatus.RUNNING, 1L, 1));
            assertEquals(1, dCount("guard.delay.noop"));
        }

        @Test
        void match_failStuckJob_acted() {
            when(jobStore.find(any(JobStub.class))).thenReturn(jobRecord(JobAttemptStatus.RUNNING, 1L, 1));
            when(actions.failJob(any())).thenReturn(true);
            listener.on(jobMsg(GuardConst.RoutingKeys.STUCK_JOB, JobAttemptStatus.RUNNING, 1L, 1));
            verify(actions).failJob(any(JobStateRecord.class));
            assertEquals(1, dCount("guard.delay.acted"));
        }

        @Test
        void match_failStuckJob_notActed() {
            when(jobStore.find(any(JobStub.class))).thenReturn(jobRecord(JobAttemptStatus.RUNNING, 1L, 1));
            when(actions.failJob(any())).thenReturn(false);
            listener.on(jobMsg(GuardConst.RoutingKeys.STUCK_JOB, JobAttemptStatus.RUNNING, 1L, 1));
            verify(actions).failJob(any(JobStateRecord.class));
            assertThat(dCount("guard.delay.acted")).isZero();
            assertThat(dCount("guard.delay.noop")).isZero();
        }

        @Test
        void match_cancelingJob_completesAsCanceled() {
            when(jobStore.find(any(JobStub.class))).thenReturn(jobRecord(JobAttemptStatus.CANCELING, 1L, 1));
            when(actions.completeStuckCanceling(any())).thenReturn(true);
            listener.on(jobMsg(GuardConst.RoutingKeys.STUCK_JOB, JobAttemptStatus.CANCELING, 1L, 1));
            verify(actions).completeStuckCanceling(any(JobStateRecord.class));
            verify(actions, never()).failJob(any(JobStateRecord.class));
            assertEquals(1, dCount("guard.delay.acted"));
        }
    }

    @Nested
    class DelayedJob {
        @Test
        void notMatch_noOp() {
            when(jobStore.find(any(JobStub.class))).thenReturn(null);
            listener.on(jobMsg(GuardConst.RoutingKeys.STUCK_DELAYED_JOB, JobAttemptStatus.DELAYED, 1L, 1));
            assertEquals(1, dCount("guard.delay.noop"));
        }

        @Test
        void match_promote_acted() {
            when(jobStore.find(any(JobStub.class))).thenReturn(jobRecord(JobAttemptStatus.DELAYED, 1L, 1));
            when(actions.promoteDelayed(any())).thenReturn(true);
            listener.on(jobMsg(GuardConst.RoutingKeys.STUCK_DELAYED_JOB, JobAttemptStatus.DELAYED, 1L, 1));
            verify(actions).promoteDelayed(any(JobStateRecord.class));
            assertEquals(1, dCount("guard.delay.acted"));
        }

        @Test
        void match_promote_noOp() {
            when(jobStore.find(any(JobStub.class))).thenReturn(jobRecord(JobAttemptStatus.DELAYED, 1L, 1));
            when(actions.promoteDelayed(any())).thenReturn(false);
            listener.on(jobMsg(GuardConst.RoutingKeys.STUCK_DELAYED_JOB, JobAttemptStatus.DELAYED, 1L, 1));
            assertEquals(1, dCount("guard.delay.noop"));
        }
    }

    @Nested
    class Runner {
        @Test
        void heartbeatAlive_noOp() {
            when(actions.recoverStuckRunner(any(RunnerStub.class)))
                    .thenReturn(new StuckRecoveryActions.RunnerRecovery(true, List.of(), 0));
            listener.on(runnerMsg(GuardConst.RoutingKeys.STUCK_RUNNER, 7L));
            assertEquals(1, dCount("guard.delay.noop"));
        }

        @Test
        void actedJobs_actedMetric() {
            when(actions.recoverStuckRunner(any(RunnerStub.class)))
                    .thenReturn(new StuckRecoveryActions.RunnerRecovery(
                            false, List.of(JobStub.of(1L, 1, 1)), 0));
            listener.on(runnerMsg(GuardConst.RoutingKeys.STUCK_RUNNER, 7L));
            verify(actions).recoverStuckRunner(any(RunnerStub.class));
            assertEquals(1, dCount("guard.delay.acted"));
        }

        @Test
        void conflicts_noOpMetric() {
            when(actions.recoverStuckRunner(any(RunnerStub.class)))
                    .thenReturn(new StuckRecoveryActions.RunnerRecovery(false, List.of(), 1));
            listener.on(runnerMsg(GuardConst.RoutingKeys.STUCK_RUNNER, 7L));
            assertEquals(1, dCount("guard.delay.noop"));
        }

        @Test
        void noJobs_noMetric() {
            when(actions.recoverStuckRunner(any(RunnerStub.class)))
                    .thenReturn(new StuckRecoveryActions.RunnerRecovery(false, List.of(), 0));
            listener.on(runnerMsg(GuardConst.RoutingKeys.STUCK_RUNNER, 7L));
            assertThat(dCount("guard.delay.acted")).isZero();
            assertThat(dCount("guard.delay.noop")).isZero();
        }
    }

    @Nested
    class Cleanup {
        @Test
        void match_acted() {
            when(pipelineStore.find(any(PipelineStub.class))).thenReturn(pipelineRecord(PipelineStatus.SUCCESS, 1L));
            listener.on(pipelineMsg(GuardConst.RoutingKeys.CLEANUP, PipelineStatus.SUCCESS, 1L));
            verify(cleanupService).cleanup(any(PipelineStub.class), any(PipelineStateRecord.class));
            assertEquals(1, dCount("guard.delay.acted"));
        }

        @Test
        void notMatch_noOp() {
            when(pipelineStore.find(any(PipelineStub.class))).thenReturn(null);
            listener.on(pipelineMsg(GuardConst.RoutingKeys.CLEANUP, PipelineStatus.SUCCESS, 1L));
            assertEquals(1, dCount("guard.delay.noop"));
            verify(cleanupService, never()).cleanup(any(PipelineStub.class), any(PipelineStateRecord.class));
        }
    }

    @Nested
    class Orphan {
        @Test
        void marked_acted() {
            when(actions.markOrphanFailed(any())).thenReturn(true);
            listener.on(pipelineMsg(GuardConst.RoutingKeys.ORPHAN, PipelineStatus.CREATED, 1L));
            verify(actions).markOrphanFailed(any(PipelineStub.class));
            assertEquals(1, dCount("guard.delay.acted"));
        }

        @Test
        void notMarked_noOp() {
            when(actions.markOrphanFailed(any())).thenReturn(false);
            listener.on(pipelineMsg(GuardConst.RoutingKeys.ORPHAN, PipelineStatus.CREATED, 1L));
            assertEquals(1, dCount("guard.delay.noop"));
        }
    }
}
