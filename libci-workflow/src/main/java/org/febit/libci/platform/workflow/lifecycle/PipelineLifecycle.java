/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.common.etcd.store.SidePut;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.annotation.VisibleForTesting;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.LifecycleErrors;
import org.febit.libci.platform.workflow.component.LifecycleMetrics;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.model.state.StageStateRecord;
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.PipelineStore;
import org.febit.libci.platform.workflow.store.StageStore;

import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class PipelineLifecycle {

    private final LifecycleMetrics metrics;
    private final LifecycleAdvanceHelper advanceHelper;

    private final PipelineStore store;
    private final StageStore stageStore;
    private final JobStore jobStore;

    private final PipelineRepo repo;

    private final JobLifecycle jobLifecycle;
    private final StageLifecycle stageLifecycle;
    private final Actor actor;

    private PipelineStateRecord require(PipelineStub stub) {
        var state = store.find(stub);
        if (state == null) {
            throw LifecycleErrors.LIFECYCLE_PIPELINE_NOT_FOUND.exception(
                    "Pipeline state not found: {0}", stub);
        }
        return state;
    }

    public IResponse<PipelineStub> trigger(PipelineStub stub) {
        var initialResult = initial(stub);
        if (initialResult.isFailed()) {
            return initialResult.cleanData();
        }
        var startResult = start(stub);
        if (startResult.isFailed()) {
            return startResult.cleanData();
        }
        return IResponse.ok(stub);
    }

    public IResponse<PipelineState> advance(PipelineStub stub) {
        return advanceHelper.withRetry(stub, this::advanceOnce);
    }

    public IResponse<PipelineState> failStuck(PipelineStateRecord state) {
        var stub = state.key();
        var next = state.value().withStatus(PipelineStatus.FAILED);
        var rev = store.cas(stub, next, state.revision());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Pipeline force-fail CAS conflict pipeline={}", stub);
            return LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.casFailed(stub);
        }
        log.warn("[Workflow] Pipeline force-failed pipeline={} from={}", stub, state.status());
        return IResponse.ok(next);
    }

    public IResponse<PipelineState> advanceOnce(PipelineStub stub) {
        var pipe = require(stub);
        return switch (pipe.value().status()) {
            case CREATED -> advanceCreated(pipe);
            case CANCELING, RUNNING -> advanceNextStage(pipe);
            case SUCCESS, FAILED, CANCELED, RETRY_RESETTING -> IResponse.ok(pipe.value());
        };
    }

    private IResponse<PipelineState> advanceCreated(PipelineStateRecord prev) {
        log.info("[Workflow] Pipeline advance skipped: still CREATED (not started) pipeline={}", prev.key());
        return LifecycleErrors.LIFECYCLE_PIPELINE_STATE_CONFLICT.response(
                "Pipeline state conflict: current status is {0}", prev.status()
        );
    }

    private IResponse<PipelineState> advanceNextStage(PipelineStateRecord pipe) {
        var prevStage = pipe.currentStage();
        var prevStageState = stageStore.find(prevStage);
        if (prevStageState == null) {
            log.info("[Workflow] Pipeline advance skipped: current stage cleaned stage={}", prevStage);
            return LifecycleErrors.LIFECYCLE_STAGE_NOT_FOUND.response(
                    "Stage state not found: {0}", prevStage
            );
        }
        if (!prevStageState.isTerminal()) {
            return advanceStage(pipe, prevStage, pipe.value());
        }

        if (prevStage.stageIid() == pipe.value().stageCount()) {
            return complete(pipe, prevStageState);
        }

        var nextStage = prevStage.toNext();
        var nextStageState = stageStore.find(nextStage);
        if (nextStageState == null) {
            return LifecycleErrors.LIFECYCLE_STAGE_NOT_FOUND.response(
                    "Stage state not found: {0}", nextStage
            );
        }

        var next = pipe.value().withStageIid(nextStage.stageIid());
        var rev = store.cas(pipe.key(), next, pipe.revision());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Pipeline stage already advanced pipeline={}", pipe.key());
            return LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.casFailed(pipe.key());
        }
        return advanceStage(pipe, nextStage, next);
    }

    private IResponse<PipelineState> advanceStage(
            PipelineStateRecord pipe, StageStub stage, PipelineState onSuccess) {
        var advanced = stageLifecycle.advanceOnce(stage);
        if (advanced.isFailed()) {
            log.info(
                    "[Workflow] Advance stage failed stage={} pipeline={} response={}",
                    stage, pipe.key(), advanced
            );
            return advanced.cleanData();
        }
        return IResponse.ok(onSuccess);
    }

    public IResponse<Void> cancel(PipelineStub stub) {
        var pipe = require(stub);
        if (pipe.status() == PipelineStatus.CANCELING || pipe.status() == PipelineStatus.CANCELED) {
            // Cancel is idempotent: a repeated request must observe the same accepted outcome.
            log.info("[Workflow] Pipeline cancel already accepted pipeline={} status={}", stub, pipe.status());
            return IResponse.ok();
        }
        if (pipe.status() != PipelineStatus.RUNNING) {
            log.info("[Workflow] Pipeline cancel failed: not cancelable pipeline={} status={}", stub, pipe.status());
            return LifecycleErrors.LIFECYCLE_PIPELINE_DISALLOWED_BY_STATE.response(
                    "Operation not allowed in the pipeline's current state: {0}", pipe.status()
            );
        }

        var stage = pipe.currentStage();
        var stagePrev = stageStore.find(stage);
        if (stagePrev == null) {
            log.info("[Workflow] Pipeline cancel failed: current stage cleaned pipeline={} stage={}", stub, stage);
            return LifecycleErrors.LIFECYCLE_STAGE_NOT_FOUND
                    .response("Stage state not found: {0}", stage);
        }
        if (stagePrev.status() != StageStatus.RUNNING) {
            log.info(
                    "[Workflow] Pipeline cancel failed: stage not running pipeline={} stageStatus={}",
                    stub, stagePrev.status()
            );
            return LifecycleErrors.LIFECYCLE_STAGE_STATE_CONFLICT.response(
                    "Stage state conflict: current status is {0}", stagePrev.status()
            );
        }

        var current = actor.unwrap();
        var pipeNext = pipe.value().withStatus(PipelineStatus.CANCELING)
                .withCanceledBy(current != null ? current.identifier() : null);
        var stageNext = stagePrev.value()
                .withStatus(StageStatus.CANCELING)
                .withFate(StageFate.CANCEL);
        var side = SidePut.ofCas(StageStore.CODEC, stage, stageNext, stagePrev.revision());

        var rev = store.cas(stub, pipeNext, pipe.revision(), side);
        if (rev.isEmpty()) {
            log.info("[Workflow] Pipeline cancel CAS conflict pipeline={}", stub);
            return LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.casFailed(stub);
        }
        log.info("[Workflow] Pipeline + stage marked as canceling pipeline={} stage={}", stub, stage);
        var advanced = stageLifecycle.advance(stage);
        if (advanced.isFailed()) {
            log.warn(
                    "[Workflow] Pipeline cancel accepted but stage advance failed pipeline={} stage={} response={}",
                    stub, stage, advanced
            );
        }
        return IResponse.ok();
    }

    public IResponse<List<JobAttemptStub>> retry(PipelineStub stub, List<JobStub> selectedJobs) {
        if (selectedJobs.isEmpty()) {
            return LifecycleErrors.LIFECYCLE_JOB_SELECTION_REQUIRED.response(
                    "No job selected to retry for pipeline {0}", stub.pipelineId());
        }

        var retryableJobs = loadRetryableJobs(selectedJobs);
        if (retryableJobs.isFailed()) {
            return retryableJobs.cleanData();
        }

        var pipe = require(stub);
        var lock = lockForRetry(stub, pipe);
        if (lock.isFailed()) {
            return lock.cleanData();
        }
        metrics.pipelines().retried();
        log.info("[Workflow] Retry started pipeline={} jobs={}", stub, selectedJobs.size());

        var retriedJobResult = jobLifecycle.batchInitialRetry(retryableJobs.getData());
        if (retriedJobResult.isFailed()) {
            return retriedJobResult.cleanData();
        }

        var newAttempts = Lists.collect(
                retriedJobResult.getData(),
                JobStateRecord::attempt
        );
        var startStageIid = selectedJobs.stream()
                .mapToInt(JobStub::stageIid)
                .min()
                .orElseThrow();
        cascadeForRetry(stub, startStageIid);

        var released = releaseRetryLock(stub, pipe, lock.getData(), startStageIid);
        if (released.isFailed()) {
            return released.cleanData();
        }
        return advanceAfterRetry(stub, newAttempts);
    }

    private IResponse<List<JobStateRecord>> loadRetryableJobs(List<JobStub> selectedJobs) {
        var referJobs = new ArrayList<JobStateRecord>(selectedJobs.size());
        for (var jobStub : selectedJobs) {
            var job = jobStore.find(jobStub);
            if (job == null) {
                log.debug("[Workflow] Retry skipped: job state missing job={}", jobStub);
                return LifecycleErrors.LIFECYCLE_JOB_NOT_FOUND.response(
                        "Job state not found: {0}", jobStub
                );
            }
            var status = job.value().status();
            if (status != JobAttemptStatus.FAILED && status != JobAttemptStatus.CANCELED) {
                log.debug("[Workflow] Retry skipped: job not retryable job={} status={}", jobStub, status);
                return LifecycleErrors.LIFECYCLE_JOB_DISALLOWED_BY_STATE.response(
                        "Operation not allowed in the job's current state: {0}", status
                );
            }
            referJobs.add(job);
        }
        return IResponse.ok(referJobs);
    }

    private IResponse<RetryLock> lockForRetry(PipelineStub stub, PipelineStateRecord pipe) {
        var originalStatus = pipe.status();
        switch (originalStatus) {
            case RUNNING, FAILED, CANCELED -> {
            }
            case SUCCESS -> {
                return LifecycleErrors.LIFECYCLE_PIPELINE_DISALLOWED_BY_STATE.response(
                        "Operation not allowed in the pipeline's current state: {0}", originalStatus);
            }
            case CREATED, CANCELING, RETRY_RESETTING -> {
                return LifecycleErrors.LIFECYCLE_PIPELINE_STATE_CONFLICT.response(
                        "Pipeline state conflict: current status is {0}", originalStatus);
            }
        }
        var locked = pipe.value().withStatus(PipelineStatus.RETRY_RESETTING);
        var lockRev = store.cas(stub, locked, pipe.revision());
        if (lockRev.isEmpty()) {
            log.debug("[Workflow] Retry lock CAS conflict pipeline={} expectedRev={}", stub, pipe.revision());
            return LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.casFailed(stub);
        }
        return IResponse.ok(new RetryLock(locked, lockRev.getAsLong()));
    }

    private void cascadeForRetry(PipelineStub stub, int startStageIid) {
        var reset = stageLifecycle.resetForRetry(stub, startStageIid);
        if (reset.isFailed()) {
            log.warn(
                    "[Workflow] Retry continues with stages not reset pipeline={} from={} response={}",
                    stub, startStageIid, reset
            );
        }
        var recovered = jobLifecycle.recoverSkippedForRetry(stub, startStageIid);
        if (recovered.isFailed()) {
            log.warn(
                    "[Workflow] Retry continues with skipped jobs not recovered pipeline={} from={} response={}",
                    stub, startStageIid, recovered
            );
        }
    }

    private IResponse<PipelineState> releaseRetryLock(
            PipelineStub stub, PipelineStateRecord pipe, RetryLock lock, int startStageIid
    ) {
        var released = lock.locked()
                .withStatus(PipelineStatus.RUNNING)
                .withStageIid(Math.min(pipe.value().stageIid(), startStageIid));
        var relRev = store.cas(stub, released, lock.revision());
        if (relRev.isEmpty()) {
            log.debug("[Workflow] Retry unlock CAS conflict pipeline={} expectedRev={} startStage={}",
                    stub, lock.revision(), startStageIid);
            return LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.casFailed(stub);
        }
        return IResponse.ok(released);
    }

    private IResponse<List<JobAttemptStub>> advanceAfterRetry(
            PipelineStub stub, List<JobAttemptStub> newAttempts
    ) {
        var advanced = advance(stub);
        if (advanced.isFailed()) {
            log.info("[Workflow] Retry advance failed pipeline={} response={}", stub, advanced);
            return advanced.cleanData();
        }
        log.info("[Workflow] Retry completed pipeline={} attempts={}", stub, newAttempts.size());
        return IResponse.ok(newAttempts);
    }

    @VisibleForTesting
    IResponse<PipelineState> complete(PipelineStateRecord pipe, StageStateRecord lastStage) {
        if (pipe.status().isTerminal()) {
            log.debug("[Workflow] Pipeline already finalized pipeline={} status={}", pipe.key(), pipe.status());
            return IResponse.ok(pipe.value());
        }
        var finalStatus = switch (lastStage.value().fate()) {
            case CANCEL -> PipelineStatus.CANCELED;
            case FAIL -> PipelineStatus.FAILED;
            case FINE -> PipelineStatus.SUCCESS;
        };
        var next = pipe.value().withStatus(finalStatus);
        var rev = store.cas(pipe.key(), next, pipe.revision());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Pipeline finalize CAS conflict pipeline={} status={}", pipe.key(), finalStatus);
            return LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.casFailed(pipe.key());
        }
        log.info("[Workflow] Pipeline finalized pipeline={} status={}", pipe.key(), finalStatus);
        return IResponse.ok(next);
    }

    @VisibleForTesting
    IResponse<Void> initial(PipelineStub stub) {
        var po = repo.require(stub);
        if (po.getStatus() != PipelineStatus.CREATED) {
            return LifecycleErrors.LIFECYCLE_PIPELINE_STATE_CONFLICT.response(
                    "Pipeline state conflict: current status is {0}", po.getStatus()
            );
        }

        var stageCount = po.getStageCount();
        var stages = new ArrayList<SidePut<StageStub, StageState>>(stageCount);
        for (int stageIid = 1; stageIid <= stageCount; stageIid++) {
            stages.add(SidePut.of(
                    StageStore.CODEC,
                    StageStub.of(stub, stageIid),
                    StageState.ofWaiting()
            ));
        }

        var state = PipelineState.builder()
                .stageIid(1)
                .stageCount(stageCount)
                .status(PipelineStatus.CREATED)
                .initiatedAt(po.getCreatedAt())
                .build();

        var rev = store.putIfAbsent(stub, state, stages.toArray(SidePut[]::new));
        if (rev.isEmpty()) {
            log.info("[Workflow] Pipeline init skipped: code=LIFECYCLE_PIPELINE_ALREADY_INITIALIZED pipeline={}", stub);
            return LifecycleErrors.LIFECYCLE_PIPELINE_ALREADY_INITIALIZED.response(
                    "Pipeline state already initialized: {0}", stub
            );
        }
        var jobInitResult = jobLifecycle.initial(stub);
        if (jobInitResult.isFailed()) {
            log.warn("[Workflow] Job init failed pipeline={} response={}", stub, jobInitResult);
            metrics.pipelines().initFailed();
            return jobInitResult;
        }

        log.info("[Workflow] Pipeline states initialized pipeline={}", stub);
        return IResponse.ok();
    }

    @VisibleForTesting
    IResponse<Void> start(PipelineStub stub) {
        var pipe = require(stub);
        if (pipe.status() != PipelineStatus.CREATED) {
            log.info("[Workflow] Pipeline start failed: not CREATED pipeline={} status={}", stub, pipe.status());
            return LifecycleErrors.LIFECYCLE_PIPELINE_STATE_CONFLICT.response(
                    "Pipeline state conflict: current status is {0}", pipe.status()
            );
        }

        var next = pipe.value().withStatus(PipelineStatus.RUNNING);
        var rev = store.cas(stub, next, pipe.revision());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Pipeline start CAS conflict pipeline={}", stub);
            return LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.casFailed(stub);
        }

        log.info("[Workflow] Pipeline started pipeline={}", stub);
        var stage = StageStub.of(stub, next.stageIid());
        var advanceResult = stageLifecycle.advance(stage);
        if (advanceResult.isFailed()) {
            log.warn(
                    "[Workflow] Failed to advance stage during start: stage={} pipeline={} response={}",
                    stage, stub, advanceResult
            );
            return advanceResult.cleanData();
        }
        return IResponse.ok();
    }

    private record RetryLock(PipelineState locked, long revision) {
    }

}
