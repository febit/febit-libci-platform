/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.guard;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.workflow.contract.model.JobReport;
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.lifecycle.JobsEvaluation;
import org.febit.libci.platform.workflow.lifecycle.Lifecycle;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.service.OrphanTerminationService;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.RunnerStore;

import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class StuckRecoveryActions {

    private final OrphanTerminationService orphanTermination;
    private final Lifecycle<PipelineState, StageState, JobState> lifecycle;
    private final JobStore jobStore;
    private final RunnerStore runnerStore;
    private final JobAttemptRepo jobAttemptRepo;

    public boolean failStaleCreated(PipelineStateRecord state) {
        return markFailed(state, "[Guard] Stale CREATED pipeline marked FAILED pipe={}");
    }

    public boolean failRetryResetting(PipelineStateRecord state) {
        return markFailed(state, "[Guard] Stuck RETRY_RESETTING pipeline marked FAILED pipe={}");
    }

    public boolean failJob(JobStateRecord state) {
        return failJob(state, "stuck");
    }

    public boolean failJob(JobStateRecord state, String reason) {
        var report = JobReport.builder()
                .stub(state.attempt())
                .status(JobAttemptStatus.FAILED)
                .failureReason(reason)
                .completedAt(Instant.now())
                .build();
        var completed = lifecycle.job().complete(report);
        if (completed.isOk()) {
            log.warn("[Guard] Stuck job marked FAILED job={} reason={}", state.attempt(), reason);
            return true;
        }
        if (completed.error() == LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED) {
            log.info("[Guard] Stuck job CAS conflict, skipped job={}", state.attempt());
        }
        return false;
    }

    public RunnerRecovery recoverStuckRunner(RunnerStub runner) {
        if (runnerStore.heartbeat().isAlive(runner)) {
            return new RunnerRecovery(true, List.of(), 0);
        }
        var acted = new ArrayList<JobStub>();
        int conflicts = 0;
        for (var po : jobAttemptRepo.listRunningByRunner(runner.id())) {
            var job = JobStub.of(po);
            var state = jobStore.find(job);
            if (state == null || state.status() != JobAttemptStatus.RUNNING) {
                continue;
            }
            if (failJob(state, "runner_heartbeat_lost")) {
                acted.add(job);
            } else {
                conflicts++;
            }
        }
        return new RunnerRecovery(false, acted, conflicts);
    }

    public boolean completeStuckCanceling(JobStateRecord state) {
        var report = JobReport.builder()
                .stub(state.attempt())
                .status(JobAttemptStatus.CANCELED)
                .failureReason("canceling_stuck")
                .completedAt(Instant.now())
                .build();
        var completed = lifecycle.job().complete(report);
        if (completed.isOk()) {
            log.warn("[Guard] Stuck canceling job marked CANCELED job={}", state.attempt());
            return true;
        }
        if (completed.error() == LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED) {
            log.info("[Guard] Stuck canceling job CAS conflict, skipped job={}", state.attempt());
        }
        return false;
    }

    public boolean promoteDelayed(JobStateRecord state) {
        if (state.status() != JobAttemptStatus.DELAYED) {
            return false;
        }
        var result = lifecycle.job().promoteDelayed(state.attempt());
        if (result.isOk()) {
            log.warn("[Guard] Delayed job promoted to SCHEDULED job={}", state.attempt());
            return true;
        }
        if (result.error() == LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED) {
            log.info("[Guard] Delayed job promote CAS conflict, skipped job={}", state.attempt());
        }
        return false;
    }

    public boolean markOrphanFailed(PipelineStub stub) {
        if (!orphanTermination.fail(stub)) {
            return false;
        }
        log.warn("[Guard] Orphan DB marked FAILED pipe={}", stub);
        return true;
    }

    public LifecycleResult<PipelineState> tryAdvance(PipelineStub stub, PipelineStateRecord state) {
        var evaluation = JobsEvaluation.of(jobStore.listIn(state.currentStage()));
        if (!evaluation.allTerminal() && !evaluation.allCreated()) {
            return LifecycleResult.ok(state.value());
        }
        return lifecycle.pipeline().advance(stub);
    }

    private boolean markFailed(PipelineStateRecord state, String logTemplate) {
        var stub = state.key();
        var result = lifecycle.pipeline().failStuck(state.key());
        if (result.isOk()) {
            log.warn(logTemplate, stub);
            return true;
        }
        if (result.error() == LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED) {
            log.info("[Guard] Stuck pipeline CAS conflict, skipped pipe={}", stub);
        }
        return false;
    }

    public record RunnerRecovery(boolean heartbeatAlive, List<JobStub> acted, int conflicts) {
    }
}
