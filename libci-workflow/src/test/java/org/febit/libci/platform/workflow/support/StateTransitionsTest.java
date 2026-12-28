/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.support;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.Result;
import org.febit.libci.platform.workflow.contract.state.StageState;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StateTransitionsTest {

    @Mock
    private Actor actor;

    private StateTransitionsImpl transitions() {
        return new StateTransitionsImpl(actor);
    }

    private void actorIs(String identifier) {
        when(actor.unwrap()).thenReturn(actor);
        when(actor.identifier()).thenReturn(identifier);
    }

    private static JobState baseJob() {
        return JobState.builder()
                .jobId(1L).stageIid(1).jobIid(1).attempt(1)
                .status(JobAttemptStatus.CREATED).retryMax(0)
                .dependencies(List.of()).dependents(List.of())
                .when(RunWhen.ON_SUCCESS).initiatedAt(Instant.EPOCH)
                .build();
    }

    private static PipelineState createdPipeline() {
        return PipelineState.builder()
                .status(PipelineStatus.CREATED).stageCount(2).stageIid(1)
                .initiatedAt(Instant.EPOCH).build();
    }

    @Test
    void onRetry_bumpsAttemptAndClearsRuntimeFields() {
        var refer = baseJob().toBuilder()
                .attempt(3).status(JobAttemptStatus.FAILED).retryMax(2)
                .runnerId(9L).result(Result.ofReason("fail"))
                .scheduledAt(Instant.EPOCH).startedAt(Instant.EPOCH)
                .manualConfirmedBy("u").canceledBy("u").completedAt(Instant.EPOCH)
                .delayedUntil(Instant.EPOCH)
                .build();

        var retry = transitions().onRetry(refer);

        assertThat(retry.attempt()).isEqualTo(4);
        assertThat(retry.status()).isEqualTo(JobAttemptStatus.CREATED);
        assertThat(retry.manualConfirmedAt()).isNotNull();
        assertThat(retry.initiatedAt()).isNotNull();
        assertThat(retry.jobId()).isEqualTo(1L);
        assertThat(retry.retryMax()).isEqualTo(2);
        assertThat(retry.when()).isEqualTo(RunWhen.ON_SUCCESS);
        assertThat(retry.runnerId()).isNull();
        assertThat(retry.result()).isNull();
        assertThat(retry.scheduledAt()).isNull();
        assertThat(retry.startedAt()).isNull();
        assertThat(retry.manualConfirmedBy()).isNull();
        assertThat(retry.canceledBy()).isNull();
        assertThat(retry.completedAt()).isNull();
        assertThat(retry.delayedUntil()).isNull();
    }

    @Test
    void onCanceling_setsStatusWithoutCompletion() {
        var next = transitions().onCanceling(baseJob());
        assertThat(next.status()).isEqualTo(JobAttemptStatus.CANCELING);
        assertThat(next.completedAt()).isNull();
    }

    @Test
    void onCanceled_carriesReasonCompletionAndActor() {
        actorIs("user:7");
        var next = transitions().onCanceled(baseJob(), "stop");
        assertThat(next.status()).isEqualTo(JobAttemptStatus.CANCELED);
        assertThat(next.completedAt()).isNotNull();
        assertThat(next.result().failureReason()).isEqualTo("stop");
        assertThat(next.canceledBy()).isEqualTo("user:7");
    }

    @Test
    void onSkip_carriesReasonAndCompletion() {
        var next = transitions().onSkip(baseJob(), "boom");
        assertThat(next.status()).isEqualTo(JobAttemptStatus.SKIPPED);
        assertThat(next.completedAt()).isNotNull();
        assertThat(next.result().failureReason()).isEqualTo("boom");
    }

    @Test
    void onSchedule_setsScheduledAt() {
        var next = transitions().onSchedule(baseJob());
        assertThat(next.status()).isEqualTo(JobAttemptStatus.SCHEDULED);
        assertThat(next.scheduledAt()).isNotNull();
    }

    @Test
    void onDelay_setsDelayedUntil() {
        var until = Instant.now().plusSeconds(60);
        var next = transitions().onDelay(baseJob(), until);
        assertThat(next.status()).isEqualTo(JobAttemptStatus.DELAYED);
        assertThat(next.delayedUntil()).isEqualTo(until);
    }

    @Test
    void onManual_setsManualStatus() {
        var next = transitions().onManual(baseJob());
        assertThat(next.status()).isEqualTo(JobAttemptStatus.MANUAL);
    }

    @Test
    void onManualConfirm_carriesActorAndSingleTimestamp() {
        actorIs("user:9");
        var manual = baseJob().toBuilder().status(JobAttemptStatus.MANUAL).build();
        var next = transitions().onManualConfirm(manual);
        assertThat(next.status()).isEqualTo(JobAttemptStatus.SCHEDULED);
        assertThat(next.manualConfirmedBy()).isEqualTo("user:9");
        assertThat(next.scheduledAt()).isEqualTo(next.manualConfirmedAt());
    }

    @Test
    void onClaim_setsRunnerAndRunning() {
        var next = transitions().onClaim(baseJob(), RunnerStub.of(5L));
        assertThat(next.status()).isEqualTo(JobAttemptStatus.RUNNING);
        assertThat(next.runnerId()).isEqualTo(5L);
        assertThat(next.startedAt()).isNotNull();
    }

    @Test
    void onRecoverSkipped_resetsToCreated() {
        var skipped = transitions().onSkip(baseJob(), "boom");
        var next = transitions().onRecoverSkipped(skipped);
        assertThat(next.status()).isEqualTo(JobAttemptStatus.CREATED);
        assertThat(next.result()).isNull();
        assertThat(next.completedAt()).isNull();
    }

    @Test
    void onReportTerminal_carriesGivenResultAndCompletionVerbatim() {
        var result = Result.builder()
                .exitCode(3).failureReason("boom").shouldRetry(true).build();
        var completedAt = Instant.parse("2026-01-01T00:30:00Z");
        var prev = baseJob();

        var succeed = transitions().onReportTerminal(prev, JobAttemptStatus.SUCCESS, result, completedAt);
        var failed = transitions().onReportTerminal(prev, JobAttemptStatus.FAILED, result, completedAt);
        var skipped = transitions().onReportTerminal(prev, JobAttemptStatus.SKIPPED, result, completedAt);
        var canceled = transitions().onReportTerminal(prev, JobAttemptStatus.CANCELED, result, completedAt);

        assertThat(succeed.status()).isEqualTo(JobAttemptStatus.SUCCESS);
        assertThat(failed.status()).isEqualTo(JobAttemptStatus.FAILED);
        assertThat(skipped.status()).isEqualTo(JobAttemptStatus.SKIPPED);
        assertThat(canceled.status()).isEqualTo(JobAttemptStatus.CANCELED);
        for (var next : List.of(succeed, failed, skipped, canceled)) {
            assertThat(next.result()).isSameAs(result);
            assertThat(next.completedAt()).isEqualTo(completedAt);
        }
    }

    @Test
    void pipeline_startSetsRunningStartedAtAndKeepsStage() {
        var next = transitions().advance(createdPipeline(), PipelineStatus.RUNNING);
        assertThat(next.status()).isEqualTo(PipelineStatus.RUNNING);
        assertThat(next.stageIid()).isEqualTo(1);
        assertThat(next.startedAt()).isNotNull();
        assertThat(next.completedAt()).isNull();
    }

    @Test
    void pipeline_terminalSetsCompletedAt() {
        var succeed = transitions().advance(createdPipeline(), PipelineStatus.SUCCESS);
        assertThat(succeed.status()).isEqualTo(PipelineStatus.SUCCESS);
        assertThat(succeed.completedAt()).isNotNull();
        var fail = transitions().advance(createdPipeline(), PipelineStatus.FAILED);
        assertThat(fail.status()).isEqualTo(PipelineStatus.FAILED);
        assertThat(fail.completedAt()).isNotNull();
    }

    @Test
    void pipeline_cancelingCarriesActor() {
        actorIs("user:3");
        var prev = createdPipeline();
        var next = transitions().advance(prev, PipelineStatus.CANCELING, prev.stageIid());
        assertThat(next.status()).isEqualTo(PipelineStatus.CANCELING);
        assertThat(next.canceledBy()).isEqualTo("user:3");
    }

    @Test
    void pipeline_cancelingKeepsStage() {
        var prev = createdPipeline();
        var next = transitions().advance(prev, PipelineStatus.CANCELING, 2);
        assertThat(next.status()).isEqualTo(PipelineStatus.CANCELING);
        assertThat(next.stageIid()).isEqualTo(2);
    }

    @Test
    void pipeline_retryResetsClearsCompletedAt() {
        var failed = transitions().advance(createdPipeline(), PipelineStatus.FAILED);
        assertThat(failed.completedAt()).isNotNull();

        var resetting = transitions().advance(failed, PipelineStatus.RETRY_RESETTING);
        assertThat(resetting.completedAt()).isNull();

        var resumed = transitions().advance(resetting, PipelineStatus.RUNNING);
        assertThat(resumed.completedAt()).isNull();
    }

    @Test
    void pipeline_recompletesWithFreshCompletedAtAfterRetry() {
        var failed = transitions().advance(createdPipeline(), PipelineStatus.FAILED);
        var resetting = transitions().advance(failed, PipelineStatus.RETRY_RESETTING);
        var resumed = transitions().advance(resetting, PipelineStatus.RUNNING);

        var succeeded = transitions().advance(resumed, PipelineStatus.SUCCESS);
        assertThat(resumed.completedAt()).isNull();
        assertThat(succeeded.completedAt()).isNotNull();
    }

    @Test
    void pipeline_retryResettingAndResumeManageStage() {
        var locked = transitions().advance(createdPipeline(), PipelineStatus.RETRY_RESETTING);
        assertThat(locked.status()).isEqualTo(PipelineStatus.RETRY_RESETTING);
        var resumed = transitions().advance(locked, PipelineStatus.RUNNING, 2);
        assertThat(resumed.status()).isEqualTo(PipelineStatus.RUNNING);
        assertThat(resumed.stageIid()).isEqualTo(2);
    }

    @Test
    void pipeline_advanceStageUpdatesOnlyStage() {
        var prev = createdPipeline();
        var next = transitions().advance(prev, prev.status(), 2);
        assertThat(next.status()).isEqualTo(PipelineStatus.CREATED);
        assertThat(next.stageIid()).isEqualTo(2);
    }

    @Test
    void stage_startSetsRunningStartedAtAndFate() {
        var next = transitions().advance(StageState.ofWaiting(), StageStatus.RUNNING, StageFate.FAIL);
        assertThat(next.status()).isEqualTo(StageStatus.RUNNING);
        assertThat(next.startedAt()).isNotNull();
        assertThat(next.completedAt()).isNull();
        assertThat(next.fate()).isEqualTo(StageFate.FAIL);
    }

    @Test
    void stage_fateEscalationKeepsRunningStartedAt() {
        var running = transitions().advance(StageState.ofWaiting(), StageStatus.RUNNING, StageFate.FINE);
        var next = transitions().advance(running, StageStatus.RUNNING, StageFate.FAIL);
        assertThat(next.startedAt()).isEqualTo(running.startedAt());
        assertThat(next.completedAt()).isNull();
        assertThat(next.fate()).isEqualTo(StageFate.FAIL);
    }

    @Test
    void stage_completeSetsTerminalCompletionAndFate() {
        var next = transitions().advance(StageState.ofWaiting(), StageStatus.SUCCESS, StageFate.FINE);
        assertThat(next.status()).isEqualTo(StageStatus.SUCCESS);
        assertThat(next.startedAt()).isNotNull();
        assertThat(next.completedAt()).isNotNull();
        assertThat(next.fate()).isEqualTo(StageFate.FINE);
    }

    @Test
    void stage_resetClearsCompletionAndAppliesFate() {
        var running = transitions().advance(StageState.ofWaiting(), StageStatus.RUNNING, StageFate.FINE);
        var next = transitions().advance(running, StageStatus.WAITING, StageFate.FAIL);
        assertThat(next.status()).isEqualTo(StageStatus.WAITING);
        assertThat(next.startedAt()).isNull();
        assertThat(next.completedAt()).isNull();
        assertThat(next.fate()).isEqualTo(StageFate.FAIL);
    }

    @Test
    void stage_cancelingSetsCancelFate() {
        var next = transitions().advance(StageState.ofWaiting(), StageStatus.CANCELING, StageFate.CANCEL);
        assertThat(next.status()).isEqualTo(StageStatus.CANCELING);
        assertThat(next.fate()).isEqualTo(StageFate.CANCEL);
    }
}
