/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;
import org.febit.lang.util.Lists;

import org.febit.libci.platform.common.annotation.VisibleForTesting;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.state.JobStateCell;
import org.febit.libci.platform.workflow.contract.state.JobStateSpec;
import org.febit.libci.platform.workflow.contract.state.PipelineStateCell;
import org.febit.libci.platform.workflow.contract.state.PipelineStateSpec;
import org.febit.libci.platform.workflow.contract.state.StageStateSpec;
import org.febit.libci.platform.workflow.contract.store.Change;
import org.febit.libci.platform.workflow.contract.store.LifecycleStore;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

import static org.febit.libci.platform.workflow.contract.model.LifecycleResult.failed;
import static org.febit.libci.platform.workflow.contract.model.LifecycleResult.ok;

@Slf4j
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PipelineLifecycleImpl<
        P extends PipelineStateSpec,
        S extends StageStateSpec,
        J extends JobStateSpec> implements PipelineLifecycle<P, S, J> {

    private final LifecycleStore<P, S, J> store;

    private final JobLifecycleImpl<P, S, J> jobLifecycle;
    private final StageLifecycle<P, S, J> stageLifecycle;
    private final StateTransitions<P, S, J> transitions;
    private final RetryExecutor retryExecutor;

    private PipelineStateCell<P> require(PipelineStub stub) {
        var state = store.find(stub);
        if (state == null) {
            throw LifecycleErrors.LIFECYCLE_PIPELINE_NOT_FOUND.exception(
                    "Pipeline state not found: {0}", stub);
        }
        return state;
    }

    @Override
    public LifecycleResult<Void> init(PipelineStub stub) {
        return store.init(stub);
    }

    @Override
    public LifecycleResult<Void> start(PipelineStub stub) {
        var pipe = require(stub);
        if (pipe.status() != PipelineStatus.CREATED) {
            log.info("[Workflow] Pipeline start failed: not CREATED pipeline={} status={}", stub, pipe.status());
            return failed(LifecycleErrors.LIFECYCLE_PIPELINE_STATE_CONFLICT,
                    "Pipeline state conflict: current status is {0}", pipe.status());
        }

        var next = transitions.advance(pipe.value(), PipelineStatus.RUNNING);
        var rev = store.commit(Change.cas(stub, next, pipe.version()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Pipeline start CAS conflict pipeline={}", stub);
            return LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.casFailed(stub);
        }

        var stage = StageStub.of(stub, next.stageIid());
        var advanced = stageLifecycle.advance(stage);
        if (!advanced.isOk()) {
            log.warn("[Workflow] Failed to advance stage during start: stage={} pipeline={} result={}",
                    stage, stub, advanced);
            return advanced.propagate();
        }
        return ok();
    }

    @Override
    public LifecycleResult<P> advance(PipelineStub stub) {
        return retryExecutor.withRetry(stub, this::advanceOnce);
    }

    @Override
    public LifecycleResult<Void> failStuck(PipelineStub stub) {
        var state = store.find(stub);
        if (state == null) {
            return failed(LifecycleErrors.LIFECYCLE_PIPELINE_NOT_FOUND,
                    "Pipeline state not found: {0}", stub);
        }
        var next = transitions.advance(state.value(), PipelineStatus.FAILED);
        var rev = store.commit(Change.cas(stub, next, state.version()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Pipeline force-fail CAS conflict pipeline={}", stub);
            return LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.casFailed(stub);
        }
        log.warn("[Workflow] Pipeline force-failed pipeline={} from={}", stub, state.status());
        return ok();
    }

    @Override
    public LifecycleResult<Void> advanceStage(StageStub stub) {
        var advanced = stageLifecycle.advance(stub);
        return advanced.isOk() ? ok() : advanced.propagate();
    }

    private LifecycleResult<P> advanceOnce(PipelineStub stub) {
        var pipe = require(stub);
        return switch (pipe.value().status()) {
            case CREATED -> advanceCreated(pipe);
            case CANCELING, RUNNING -> advanceNextStage(pipe);
            case SUCCESS, FAILED, CANCELED, RETRY_RESETTING -> ok(pipe.value());
        };
    }

    private LifecycleResult<P> advanceCreated(PipelineStateCell<P> prev) {
        log.info("[Workflow] Pipeline advance skipped: still CREATED (not started) pipeline={}", prev.key());
        return failed(LifecycleErrors.LIFECYCLE_PIPELINE_STATE_CONFLICT,
                "Pipeline state conflict: current status is {0}", prev.status());
    }

    private LifecycleResult<P> advanceNextStage(PipelineStateCell<P> pipe) {
        var prevStage = pipe.currentStage();
        var prevStageState = store.find(prevStage);
        if (prevStageState == null) {
            log.info("[Workflow] Pipeline advance skipped: current stage cleaned stage={}", prevStage);
            return failed(LifecycleErrors.LIFECYCLE_STAGE_NOT_FOUND,
                    "Stage state not found: {0}", prevStage);
        }
        if (!prevStageState.isTerminal()) {
            return advanceStageOnce(prevStage, pipe.value());
        }

        if (prevStage.stageIid() == pipe.value().stageCount()) {
            return complete(pipe, prevStageState.value().fate());
        }

        var nextStage = prevStage.toNext();
        var nextStageState = store.find(nextStage);
        if (nextStageState == null) {
            return failed(LifecycleErrors.LIFECYCLE_STAGE_NOT_FOUND,
                    "Stage state not found: {0}", nextStage);
        }

        var prev = pipe.value();
        var next = transitions.advance(prev, prev.status(), nextStage.stageIid());
        var rev = store.commit(Change.cas(pipe.key(), next, pipe.version()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Pipeline stage already advanced pipeline={}", pipe.key());
            return LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.casFailed(pipe.key());
        }
        return advanceStageOnce(nextStage, next);
    }

    private LifecycleResult<P> advanceStageOnce(StageStub stage, P onSuccess) {
        var advanced = stageLifecycle.advanceOnce(stage);
        if (!advanced.isOk()) {
            log.info(
                    "[Workflow] Advance stage failed stage={} pipeline={} result={}",
                    stage, PipelineStub.of(stage), advanced
            );
            return advanced.propagate();
        }
        return ok(onSuccess);
    }

    @Override
    public LifecycleResult<Void> cancel(PipelineStub stub) {
        var pipe = require(stub);
        if (pipe.status() == PipelineStatus.CANCELING || pipe.status() == PipelineStatus.CANCELED) {
            // Cancel is idempotent: a repeated request must observe the same accepted outcome.
            log.info("[Workflow] Pipeline cancel already accepted pipeline={} status={}", stub, pipe.status());
            return ok();
        }
        if (pipe.status() != PipelineStatus.RUNNING) {
            log.info("[Workflow] Pipeline cancel failed: not cancelable pipeline={} status={}", stub, pipe.status());
            return failed(LifecycleErrors.LIFECYCLE_PIPELINE_DISALLOWED_BY_STATE,
                    "Operation not allowed in the pipeline's current state: {0}", pipe.status());
        }

        var stage = pipe.currentStage();
        var cancel = stageLifecycle.prepareCancel(stage);
        if (!cancel.isOk()) {
            return cancel.propagate();
        }

        var pipeNext = transitions.advance(pipe.value(), PipelineStatus.CANCELING);
        var rev = store.commit(Change.cas(stub, pipeNext, pipe.version()), cancel.value().side());
        if (rev.isEmpty()) {
            log.info("[Workflow] Pipeline cancel CAS conflict pipeline={}", stub);
            return LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.casFailed(stub);
        }
        log.info("[Workflow] Pipeline + stage marked as canceling pipeline={} stage={}", stub, stage);
        var advanced = stageLifecycle.advance(stage);
        if (!advanced.isOk()) {
            log.warn(
                    "[Workflow] Pipeline cancel accepted but stage advance failed pipeline={} stage={} result={}",
                    stub, stage, advanced
            );
        }
        return ok();
    }

    @Override
    public LifecycleResult<List<JobAttemptStub>> retry(PipelineStub stub, List<JobStub> selectedJobs) {
        if (selectedJobs.isEmpty()) {
            return failed(LifecycleErrors.LIFECYCLE_JOB_SELECTION_REQUIRED,
                    "No job selected to retry for pipeline {0}", stub.pipelineId());
        }

        var retryableJobs = loadRetryableJobs(selectedJobs);
        if (!retryableJobs.isOk()) {
            return retryableJobs.propagate();
        }

        var pipe = require(stub);
        var lock = lockForRetry(stub, pipe);
        if (!lock.isOk()) {
            return lock.propagate();
        }
        log.info("[Workflow] Retry started pipeline={} jobs={}", stub, selectedJobs.size());

        var retriedJobResult = jobLifecycle.batchInitialRetry(retryableJobs.value());
        if (!retriedJobResult.isOk()) {
            return retriedJobResult.propagate();
        }

        var newAttempts = Lists.collect(
                retriedJobResult.value(),
                JobStateCell<J>::attempt
        );
        var startStageIid = selectedJobs.stream()
                .mapToInt(JobStub::stageIid)
                .min()
                .orElseThrow();
        cascadeForRetry(stub, startStageIid);

        var released = releaseRetryLock(stub, pipe, lock.value(), startStageIid);
        if (!released.isOk()) {
            return released.propagate();
        }
        return advanceAfterRetry(stub, newAttempts);
    }

    private LifecycleResult<List<JobStateCell<J>>> loadRetryableJobs(List<JobStub> selectedJobs) {
        var referJobs = new ArrayList<JobStateCell<J>>(selectedJobs.size());
        for (var jobStub : selectedJobs) {
            var job = store.find(jobStub);
            if (job == null) {
                log.debug("[Workflow] Retry skipped: job state missing job={}", jobStub);
                return failed(LifecycleErrors.LIFECYCLE_JOB_NOT_FOUND,
                        "Job state not found: {0}", jobStub);
            }
            var status = job.value().status();
            if (status != JobAttemptStatus.FAILED && status != JobAttemptStatus.CANCELED) {
                log.debug("[Workflow] Retry skipped: job not retryable job={} status={}", jobStub, status);
                return failed(LifecycleErrors.LIFECYCLE_JOB_DISALLOWED_BY_STATE,
                        "Operation not allowed in the job's current state: {0}", status);
            }
            referJobs.add(job);
        }
        return ok(referJobs);
    }

    private LifecycleResult<RetryLock<P>> lockForRetry(PipelineStub stub, PipelineStateCell<P> pipe) {
        var originalStatus = pipe.status();
        switch (originalStatus) {
            case RUNNING, FAILED, CANCELED -> {
            }
            case SUCCESS -> {
                return failed(LifecycleErrors.LIFECYCLE_PIPELINE_DISALLOWED_BY_STATE,
                        "Operation not allowed in the pipeline's current state: {0}", originalStatus);
            }
            case CREATED, CANCELING, RETRY_RESETTING -> {
                return failed(LifecycleErrors.LIFECYCLE_PIPELINE_STATE_CONFLICT,
                        "Pipeline state conflict: current status is {0}", originalStatus);
            }
        }
        var locked = transitions.advance(pipe.value(), PipelineStatus.RETRY_RESETTING);
        var lockRev = store.commit(Change.cas(stub, locked, pipe.version()));
        if (lockRev.isEmpty()) {
            log.debug("[Workflow] Retry lock CAS conflict pipeline={} expectedVersion={}", stub, pipe.version());
            return LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.casFailed(stub);
        }
        return ok(new RetryLock(locked, lockRev.getAsLong()));
    }

    private void cascadeForRetry(PipelineStub stub, int startStageIid) {
        var reset = stageLifecycle.resetForRetry(stub, startStageIid);
        if (!reset.isOk()) {
            log.warn(
                    "[Workflow] Retry continues with stages not reset pipeline={} from={} result={}",
                    stub, startStageIid, reset
            );
        }
        var recovered = jobLifecycle.recoverSkippedForRetry(stub, startStageIid);
        if (!recovered.isOk()) {
            log.warn(
                    "[Workflow] Retry continues with skipped jobs not recovered pipeline={} from={} result={}",
                    stub, startStageIid, recovered
            );
        }
    }

    private LifecycleResult<P> releaseRetryLock(
            PipelineStub stub, PipelineStateCell<P> pipe, RetryLock<P> lock, int startStageIid
    ) {
        var released = transitions.advance(
                lock.locked(), PipelineStatus.RUNNING,
                Math.min(pipe.value().stageIid(), startStageIid)
        );
        var relRev = store.commit(Change.cas(stub, released, lock.version()));
        if (relRev.isEmpty()) {
            log.debug("[Workflow] Retry unlock CAS conflict pipeline={} expectedVersion={} startStage={}",
                    stub, lock.version(), startStageIid);
            return LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.casFailed(stub);
        }
        return ok(released);
    }

    private LifecycleResult<List<JobAttemptStub>> advanceAfterRetry(
            PipelineStub stub, List<JobAttemptStub> newAttempts
    ) {
        var advanced = advance(stub);
        if (!advanced.isOk()) {
            log.info("[Workflow] Retry advance failed pipeline={} result={}", stub, advanced);
            return advanced.propagate();
        }
        log.info("[Workflow] Retry completed pipeline={} attempts={}", stub, newAttempts.size());
        return ok(newAttempts);
    }

    @VisibleForTesting
    LifecycleResult<P> complete(PipelineStateCell<P> pipe, StageFate lastStageFate) {
        if (pipe.status().isTerminal()) {
            log.debug("[Workflow] Pipeline already finalized pipeline={} status={}", pipe.key(), pipe.status());
            return ok(pipe.value());
        }
        var next = transitions.advance(pipe.value(), switch (lastStageFate) {
            case CANCEL -> PipelineStatus.CANCELED;
            case FAIL -> PipelineStatus.FAILED;
            case FINE -> PipelineStatus.SUCCESS;
        });
        var rev = store.commit(Change.cas(pipe.key(), next, pipe.version()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Pipeline finalize CAS conflict pipeline={} status={}", pipe.key(), next.status());
            return LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.casFailed(pipe.key());
        }
        log.info("[Workflow] Pipeline finalized pipeline={} status={}", pipe.key(), next.status());
        return ok(next);
    }

    private record RetryLock<P extends PipelineStateSpec>(P locked, long version) {
    }

}
