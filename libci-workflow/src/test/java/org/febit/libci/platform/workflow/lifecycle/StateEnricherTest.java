/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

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
import org.febit.libci.platform.workflow.contract.state.StageState;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StateEnricherTest {

    @Mock
    private Actor actor;

    private StateEnricher enricher() {
        return new StateEnricher(actor);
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
    void jobCancelingSetsStatusWithoutCompletion() {
        var next = enricher().onCanceling(baseJob());
        assertThat(next.status()).isEqualTo(JobAttemptStatus.CANCELING);
        assertThat(next.completedAt()).isNull();
    }

    @Test
    void jobCanceledCarriesReasonCompletionAndActor() {
        actorIs("user:7");
        var next = enricher().onCanceled(baseJob(), "stop");
        assertThat(next.status()).isEqualTo(JobAttemptStatus.CANCELED);
        assertThat(next.completedAt()).isNotNull();
        assertThat(next.result().failureReason()).isEqualTo("stop");
        assertThat(next.canceledBy()).isEqualTo("user:7");
    }

    @Test
    void jobSkippedCarriesReasonAndCompletion() {
        var next = enricher().onSkip(baseJob(), "boom");
        assertThat(next.status()).isEqualTo(JobAttemptStatus.SKIPPED);
        assertThat(next.completedAt()).isNotNull();
        assertThat(next.result().failureReason()).isEqualTo("boom");
    }

    @Test
    void jobScheduleSetsScheduledAt() {
        var next = enricher().onSchedule(baseJob());
        assertThat(next.status()).isEqualTo(JobAttemptStatus.SCHEDULED);
        assertThat(next.scheduledAt()).isNotNull();
    }

    @Test
    void jobDelayedSetsDelayedUntil() {
        var until = Instant.now().plusSeconds(60);
        var next = enricher().onDelay(baseJob(), until);
        assertThat(next.status()).isEqualTo(JobAttemptStatus.DELAYED);
        assertThat(next.delayedUntil()).isEqualTo(until);
    }

    @Test
    void jobManualSetsManualStatus() {
        var next = enricher().onManual(baseJob());
        assertThat(next.status()).isEqualTo(JobAttemptStatus.MANUAL);
    }

    @Test
    void jobManualConfirmCarriesActorAndSingleTimestamp() {
        actorIs("user:9");
        var manual = baseJob().toBuilder().status(JobAttemptStatus.MANUAL).build();
        var next = enricher().onManualConfirm(manual);
        assertThat(next.status()).isEqualTo(JobAttemptStatus.SCHEDULED);
        assertThat(next.manualConfirmedBy()).isEqualTo("user:9");
        assertThat(next.scheduledAt()).isEqualTo(next.manualConfirmedAt());
    }

    @Test
    void jobClaimSetsRunnerAndRunning() {
        var next = enricher().onClaim(baseJob(), RunnerStub.of(5L));
        assertThat(next.status()).isEqualTo(JobAttemptStatus.RUNNING);
        assertThat(next.runnerId()).isEqualTo(5L);
        assertThat(next.startedAt()).isNotNull();
    }

    @Test
    void jobRecoverSkippedResetsToCreated() {
        var skipped = enricher().onSkip(baseJob(), "boom");
        var next = enricher().onRecoverSkipped(skipped);
        assertThat(next.status()).isEqualTo(JobAttemptStatus.CREATED);
        assertThat(next.result()).isNull();
        assertThat(next.completedAt()).isNull();
    }

    @Test
    void jobReportTerminalsCarryGivenResultAndCompletionVerbatim() {
        var result = JobState.Result.builder()
                .exitCode(3).failureReason("boom").shouldRetry(true).build();
        var completedAt = Instant.parse("2026-01-01T00:30:00Z");
        var prev = baseJob();

        var succeed = enricher().onReportTerminal(prev, JobAttemptStatus.SUCCESS, result, completedAt);
        var failed = enricher().onReportTerminal(prev, JobAttemptStatus.FAILED, result, completedAt);
        var skipped = enricher().onReportTerminal(prev, JobAttemptStatus.SKIPPED, result, completedAt);
        var canceled = enricher().onReportTerminal(prev, JobAttemptStatus.CANCELED, result, completedAt);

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
    void pipelineStartSetsRunningStartedAtAndKeepsStage() {
        var next = enricher().advance(createdPipeline(), PipelineStatus.RUNNING);
        assertThat(next.status()).isEqualTo(PipelineStatus.RUNNING);
        assertThat(next.stageIid()).isEqualTo(1);
        assertThat(next.startedAt()).isNotNull();
        assertThat(next.completedAt()).isNull();
    }

    @Test
    void pipelineTerminalSetsCompletedAt() {
        var succeed = enricher().advance(createdPipeline(), PipelineStatus.SUCCESS);
        assertThat(succeed.status()).isEqualTo(PipelineStatus.SUCCESS);
        assertThat(succeed.completedAt()).isNotNull();
        var fail = enricher().advance(createdPipeline(), PipelineStatus.FAILED);
        assertThat(fail.status()).isEqualTo(PipelineStatus.FAILED);
        assertThat(fail.completedAt()).isNotNull();
    }

    @Test
    void pipelineCancelingCarriesActor() {
        actorIs("user:3");
        var prev = createdPipeline();
        var next = enricher().advance(prev, PipelineStatus.CANCELING, prev.stageIid());
        assertThat(next.status()).isEqualTo(PipelineStatus.CANCELING);
        assertThat(next.canceledBy()).isEqualTo("user:3");
    }

    @Test
    void pipelineCancelingKeepsStage() {
        var prev = createdPipeline();
        var next = enricher().advance(prev, PipelineStatus.CANCELING, 2);
        assertThat(next.status()).isEqualTo(PipelineStatus.CANCELING);
        assertThat(next.stageIid()).isEqualTo(2);
    }

    @Test
    void pipelineRetryResetsClearsCompletedAt() {
        var failed = enricher().advance(createdPipeline(), PipelineStatus.FAILED);
        assertThat(failed.completedAt()).isNotNull();

        var resetting = enricher().advance(failed, PipelineStatus.RETRY_RESETTING);
        assertThat(resetting.completedAt()).isNull();

        var resumed = enricher().advance(resetting, PipelineStatus.RUNNING);
        assertThat(resumed.completedAt()).isNull();
    }

    @Test
    void pipelineRecompletesWithFreshCompletedAtAfterRetry() {
        var failed = enricher().advance(createdPipeline(), PipelineStatus.FAILED);
        var resetting = enricher().advance(failed, PipelineStatus.RETRY_RESETTING);
        var resumed = enricher().advance(resetting, PipelineStatus.RUNNING);

        var succeeded = enricher().advance(resumed, PipelineStatus.SUCCESS);
        assertThat(resumed.completedAt()).isNull();
        assertThat(succeeded.completedAt()).isNotNull();
    }

    @Test
    void pipelineRetryResettingAndResumeManageStage() {
        var locked = enricher().advance(createdPipeline(), PipelineStatus.RETRY_RESETTING);
        assertThat(locked.status()).isEqualTo(PipelineStatus.RETRY_RESETTING);
        var resumed = enricher().advance(locked, PipelineStatus.RUNNING, 2);
        assertThat(resumed.status()).isEqualTo(PipelineStatus.RUNNING);
        assertThat(resumed.stageIid()).isEqualTo(2);
    }

    @Test
    void pipelineAdvanceStageUpdatesOnlyStage() {
        var prev = createdPipeline();
        var next = enricher().advance(prev, prev.status(), 2);
        assertThat(next.status()).isEqualTo(PipelineStatus.CREATED);
        assertThat(next.stageIid()).isEqualTo(2);
    }

    @Test
    void stageStartSetsRunningStartedAtAndFate() {
        var next = enricher().advance(StageState.ofWaiting(), StageStatus.RUNNING, StageFate.FAIL);
        assertThat(next.status()).isEqualTo(StageStatus.RUNNING);
        assertThat(next.startedAt()).isNotNull();
        assertThat(next.completedAt()).isNull();
        assertThat(next.fate()).isEqualTo(StageFate.FAIL);
    }

    @Test
    void stageFateEscalationKeepsRunningStartedAt() {
        var running = enricher().advance(StageState.ofWaiting(), StageStatus.RUNNING, StageFate.FINE);
        var next = enricher().advance(running, StageStatus.RUNNING, StageFate.FAIL);
        assertThat(next.startedAt()).isEqualTo(running.startedAt());
        assertThat(next.completedAt()).isNull();
        assertThat(next.fate()).isEqualTo(StageFate.FAIL);
    }

    @Test
    void stageCompleteSetsTerminalCompletionAndFate() {
        var next = enricher().advance(StageState.ofWaiting(), StageStatus.SUCCESS, StageFate.FINE);
        assertThat(next.status()).isEqualTo(StageStatus.SUCCESS);
        assertThat(next.startedAt()).isNotNull();
        assertThat(next.completedAt()).isNotNull();
        assertThat(next.fate()).isEqualTo(StageFate.FINE);
    }

    @Test
    void stageResetClearsCompletionAndAppliesFate() {
        var running = enricher().advance(StageState.ofWaiting(), StageStatus.RUNNING, StageFate.FINE);
        var next = enricher().advance(running, StageStatus.WAITING, StageFate.FAIL);
        assertThat(next.status()).isEqualTo(StageStatus.WAITING);
        assertThat(next.startedAt()).isNull();
        assertThat(next.completedAt()).isNull();
        assertThat(next.fate()).isEqualTo(StageFate.FAIL);
    }

    @Test
    void stageCancelingSetsCancelFate() {
        var next = enricher().advance(StageState.ofWaiting(), StageStatus.CANCELING, StageFate.CANCEL);
        assertThat(next.status()).isEqualTo(StageStatus.CANCELING);
        assertThat(next.fate()).isEqualTo(StageFate.CANCEL);
    }
}
