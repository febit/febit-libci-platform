/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.guard;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.workflow.contract.model.JobReport;
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.lifecycle.JobLifecycle;
import org.febit.libci.platform.workflow.lifecycle.Lifecycle;
import org.febit.libci.platform.workflow.lifecycle.PipelineLifecycle;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.service.OrphanTerminationService;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.RunnerStore;

import java.time.Instant;
import java.util.List;

import static org.febit.libci.platform.workflow.store.HeartbeatLeaseMocks.mockLease;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StuckRecoveryActionsTest {

    @Mock
    private OrphanTerminationService orphanTermination;
    @Mock
    private Lifecycle<PipelineState, StageState, JobState> lifecycle;
    @Mock
    private PipelineLifecycle<PipelineState, StageState, JobState> pipelineLifecycle;
    @Mock
    private JobLifecycle<PipelineState, StageState, JobState> jobLifecycle;
    @Mock
    private JobStore jobStore;
    @Mock
    private RunnerStore runnerStore;
    @Mock
    private JobAttemptRepo jobAttemptRepo;

    @BeforeEach
    void setUp() {
        lenient().when(lifecycle.job()).thenReturn(jobLifecycle);
        lenient().when(lifecycle.pipeline()).thenReturn(pipelineLifecycle);
    }

    @InjectMocks
    private StuckRecoveryActions actions;

    private static LifecycleResult<Object> response(boolean success) {
        return success
                ? LifecycleResult.ok()
                : LifecycleResult.failed(LifecycleErrors.LIFECYCLE_JOB_CANCEL_INTERNAL_ERROR, "failed");
    }

    private static LifecycleResult<Object> casConflictResponse() {
        return LifecycleResult.failed(LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED, "conflict");
    }

    private static LifecycleResult<Object> pipelineCasConflictResponse() {
        return LifecycleResult.failed(LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED, "conflict");
    }

    private static JobStateRecord jobRecord(JobAttemptStatus status) {
        var state = JobState.builder()
                .jobId(1L).stageIid(1).jobIid(1).attempt(1)
                .status(status)
                .retryMax(0)
                .dependencies(List.of()).dependents(List.of())
                .when(RunWhen.ON_SUCCESS)
                .initiatedAt(Instant.EPOCH)
                .build();
        return new JobStateRecord(JobStub.of(1L, 1, 1), state, 1L);
    }

    private static PipelineStateRecord pipelineRecord(PipelineStatus status) {
        var state = PipelineState.builder()
                .status(status)
                .stageCount(1).stageIid(1)
                .initiatedAt(Instant.EPOCH)
                .build();
        return new PipelineStateRecord(PipelineStub.of(1L), state, 1L);
    }

    private static JobAttemptPO runningAttemptPo() {
        var po = new JobAttemptPO();
        po.setPipelineId(1L);
        po.setStageIid(1);
        po.setJobIid(1);
        po.setAttempt(1);
        return po;
    }

    @Nested
    class PromoteDelayed {

        @Test
        void nonDelayed_returnsFalse() {
            var state = jobRecord(JobAttemptStatus.RUNNING);

            assertFalse(actions.promoteDelayed(state));
            verify(jobLifecycle, never()).promoteDelayed(any());
        }

        @Test
        void delayedAndPromoted_returnsTrue() {
            var state = jobRecord(JobAttemptStatus.DELAYED);
            doReturn(response(true)).when(jobLifecycle).promoteDelayed(any());

            assertTrue(actions.promoteDelayed(state));
        }

        @Test
        void delayedCasConflict_returnsFalse() {
            var state = jobRecord(JobAttemptStatus.DELAYED);
            doReturn(casConflictResponse()).when(jobLifecycle).promoteDelayed(any());

            assertFalse(actions.promoteDelayed(state));
        }
    }

    @Nested
    class FailStuckJob {

        @Test
        void success_returnsTrue() {
            var state = jobRecord(JobAttemptStatus.RUNNING);
            doReturn(response(true)).when(jobLifecycle).complete(any());

            assertTrue(actions.failJob(state));
        }

        @Test
        void casConflict_returnsFalse() {
            var state = jobRecord(JobAttemptStatus.RUNNING);
            doReturn(casConflictResponse()).when(jobLifecycle).complete(any());

            assertFalse(actions.failJob(state));
        }

        @Test
        void defaultReasonIsStuck() {
            var state = jobRecord(JobAttemptStatus.RUNNING);
            doReturn(response(true)).when(jobLifecycle).complete(any());

            actions.failJob(state);

            var captor = ArgumentCaptor.forClass(JobReport.class);
            verify(jobLifecycle).complete(captor.capture());
            assertEquals("stuck", captor.getValue().failureReason());
        }
    }

    @Nested
    class CompleteStuckCanceling {

        @Test
        void success_returnsTrue() {
            var state = jobRecord(JobAttemptStatus.CANCELING);
            doReturn(response(true)).when(jobLifecycle).complete(any());

            assertTrue(actions.completeStuckCanceling(state));
        }

        @Test
        void casConflict_returnsFalse() {
            var state = jobRecord(JobAttemptStatus.CANCELING);
            doReturn(casConflictResponse()).when(jobLifecycle).complete(any());

            assertFalse(actions.completeStuckCanceling(state));
        }

        @Test
        void reportsCanceledStatus() {
            var state = jobRecord(JobAttemptStatus.CANCELING);
            doReturn(response(true)).when(jobLifecycle).complete(any());

            actions.completeStuckCanceling(state);

            var captor = ArgumentCaptor.forClass(JobReport.class);
            verify(jobLifecycle).complete(captor.capture());
            assertEquals(JobAttemptStatus.CANCELED, captor.getValue().status());
            assertEquals("canceling_stuck", captor.getValue().failureReason());
        }
    }

    @Nested
    class FailStaleCreated {

        @Test
        void casConflict_returnsFalse() {
            var state = pipelineRecord(PipelineStatus.CREATED);
            doReturn(pipelineCasConflictResponse()).when(pipelineLifecycle).failStuck(state.key());

            assertFalse(actions.failStaleCreated(state));
        }

        @Test
        void failSucceeded_returnsTrue() {
            var state = pipelineRecord(PipelineStatus.CREATED);
            doReturn(response(true)).when(pipelineLifecycle).failStuck(state.key());

            assertTrue(actions.failStaleCreated(state));
            verify(pipelineLifecycle).failStuck(state.key());
        }
    }

    @Nested
    class RecoverStuckRunner {

        @Test
        void alive_returnsHeartbeatAlive() {
            var runner = RunnerStub.of(7L);
            var hb = mockLease(RunnerStub.class);
            when(runnerStore.heartbeat()).thenReturn(hb);
            when(hb.isAlive(runner)).thenReturn(true);

            var result = actions.recoverStuckRunner(runner);

            assertTrue(result.heartbeatAlive());
            assertTrue(result.acted().isEmpty());
            assertEquals(0, result.conflicts());
            verify(jobAttemptRepo, never()).listRunningByRunner(anyLong());
        }

        @Test
        void notAlive_runningJob_acted() {
            var runner = RunnerStub.of(7L);
            var hb = mockLease(RunnerStub.class);
            when(runnerStore.heartbeat()).thenReturn(hb);
            when(hb.isAlive(runner)).thenReturn(false);
            when(jobAttemptRepo.listRunningByRunner(7L)).thenReturn(List.of(runningAttemptPo()));
            when(jobStore.find(any(JobStub.class))).thenReturn(jobRecord(JobAttemptStatus.RUNNING));
            doReturn(response(true)).when(jobLifecycle).complete(any());

            var result = actions.recoverStuckRunner(runner);

            assertFalse(result.heartbeatAlive());
            assertEquals(1, result.acted().size());
            assertEquals(0, result.conflicts());
        }

        @Test
        void notAlive_nonRunningJob_skipped() {
            var runner = RunnerStub.of(7L);
            var hb = mockLease(RunnerStub.class);
            when(runnerStore.heartbeat()).thenReturn(hb);
            when(hb.isAlive(runner)).thenReturn(false);
            when(jobAttemptRepo.listRunningByRunner(7L)).thenReturn(List.of(runningAttemptPo()));
            when(jobStore.find(any(JobStub.class))).thenReturn(jobRecord(JobAttemptStatus.SUCCESS));

            var result = actions.recoverStuckRunner(runner);

            assertTrue(result.acted().isEmpty());
            assertEquals(0, result.conflicts());
        }

        @Test
        void notAlive_nullState_skipped() {
            var runner = RunnerStub.of(7L);
            var hb = mockLease(RunnerStub.class);
            when(runnerStore.heartbeat()).thenReturn(hb);
            when(hb.isAlive(runner)).thenReturn(false);
            when(jobAttemptRepo.listRunningByRunner(7L)).thenReturn(List.of(runningAttemptPo()));
            when(jobStore.find(any(JobStub.class))).thenReturn(null);

            var result = actions.recoverStuckRunner(runner);

            assertTrue(result.acted().isEmpty());
            assertEquals(0, result.conflicts());
        }

        @Test
        void notAlive_failConflict_countsConflict() {
            var runner = RunnerStub.of(7L);
            var hb = mockLease(RunnerStub.class);
            when(runnerStore.heartbeat()).thenReturn(hb);
            when(hb.isAlive(runner)).thenReturn(false);
            when(jobAttemptRepo.listRunningByRunner(7L)).thenReturn(List.of(runningAttemptPo()));
            when(jobStore.find(any(JobStub.class))).thenReturn(jobRecord(JobAttemptStatus.RUNNING));
            doReturn(casConflictResponse()).when(jobLifecycle).complete(any());

            var result = actions.recoverStuckRunner(runner);

            assertTrue(result.acted().isEmpty());
            assertEquals(1, result.conflicts());
        }
    }

    @Nested
    class MarkOrphanFailed {

        @Test
        void notTerminatedByService_returnsFalse() {
            var stub = PipelineStub.of(1L);
            when(orphanTermination.fail(stub)).thenReturn(false);

            assertFalse(actions.markOrphanFailed(stub));
        }

        @Test
        void terminatedByService_returnsTrue() {
            var stub = PipelineStub.of(1L);
            when(orphanTermination.fail(stub)).thenReturn(true);

            assertTrue(actions.markOrphanFailed(stub));
        }
    }

    @Nested
    class TryAdvanceStuck {

        @Test
        void notAllTerminalOrCreated_returnsOkWithoutAdvance() {
            var state = pipelineRecord(PipelineStatus.RUNNING);
            var jobs = List.of(jobRecord(JobAttemptStatus.RUNNING));
            when(jobStore.listIn(any(StageStub.class))).thenReturn(jobs);

            var result = actions.tryAdvance(state.key(), state);

            assertTrue(result.isOk());
            verify(pipelineLifecycle, never()).advance(any());
        }

        @Test
        void allTerminal_advances() {
            var state = pipelineRecord(PipelineStatus.RUNNING);
            var jobs = List.of(jobRecord(JobAttemptStatus.FAILED));
            when(jobStore.listIn(any(StageStub.class))).thenReturn(jobs);
            doReturn(LifecycleResult.ok()).when(pipelineLifecycle).advance(any());

            actions.tryAdvance(state.key(), state);

            verify(pipelineLifecycle).advance(state.key());
        }
    }
}
