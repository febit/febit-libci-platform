/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.common.caffeine.CaffeineDebouncer;
import org.febit.lang.protocol.IResponse;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.common.util.MdcScope;
import org.febit.libci.platform.workflow.LifecycleErrors;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.StageStateRecord;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.StageStore;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

import static org.febit.lang.util.Defaults.nvl;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class StageLifecycle {

    private static final Duration STUCK_DEBOUNCE = Duration.ofSeconds(10);
    private static final Duration STUCK_MAX_DEBOUNCE = Duration.ofMinutes(1);
    private final StageStore store;
    private final JobStore jobStore;
    private final JobLifecycle jobLifecycle;
    private final LifecycleAdvanceHelper advanceHelper;
    private final CaffeineDebouncer<StageStub> stuckDebouncer
            = CaffeineDebouncer.<StageStub>builder()
            .executor(Executors.newVirtualThreadPerTaskExecutor())
            .debounce(STUCK_DEBOUNCE)
            .maxDebounce(STUCK_MAX_DEBOUNCE)
            .build();

    private static void warnStuck(StageStub stub) {
        log.warn("[Workflow] Stage no progress: job possibly stuck stage={}", stub);
    }

    public IResponse<StageState> advance(StageStub stub) {
        return advanceHelper.withRetry(stub, this::advanceOnce);
    }

    IResponse<StageState> advanceOnce(StageStub stub) {
        var state = store.find(stub);
        if (state == null) {
            log.debug("[Workflow] Stage advance skipped: state missing stage={}", stub);
            return LifecycleErrors.LIFECYCLE_STAGE_NOT_FOUND.response("Stage state not found: {0}", stub);
        }
        return switch (state.status()) {
            case WAITING -> advanceWaiting(state);
            case RUNNING -> advanceRunning(state);
            case CANCELING -> advanceCanceling(state);
            case SUCCESS, FAILED, CANCELED, SKIPPED -> IResponse.ok(state.value());
        };
    }

    private IResponse<StageState> advanceRunning(StageStateRecord stage) {
        var stub = stage.key();
        var jobs = jobStore.listIn(stub);
        var evaluation = JobsEvaluation.evaluate(jobs);
        if (evaluation.allFinalTerminal()) {
            return complete(stage, evaluation.toFate(), allSkipped(jobs) ? StageStatus.SKIPPED : null);
        }
        var marked = combineFate(stage, evaluation.toFate());
        if (marked.isFailed()) {
            return marked.cleanData();
        }
        if (!dispatch(stage.key(), jobs)) {
            stuckDebouncer.call(stub, MdcScope.wrap(StageLifecycle::warnStuck));
        }
        return IResponse.ok(stage.value());
    }

    private IResponse<StageState> advanceCanceling(StageStateRecord state) {
        var jobs = jobStore.listIn(state.key());
        var evaluation = JobsEvaluation.evaluate(jobs);
        if (evaluation.allFinalTerminal()) {
            // Fate stays CANCEL, but the reported status is SKIPPED.
            return complete(state, StageFate.CANCEL, allSkipped(jobs) ? StageStatus.SKIPPED : null);
        }
        var canceled = jobLifecycle.cancelByStage(state.key(), "Pipeline is canceling");
        if (canceled.isFailed()) {
            log.info("[Workflow] Cancel jobs in canceling stage failed: stage={}", state.key());
            return canceled.cleanData();
        }
        return IResponse.ok(state.value());
    }

    private IResponse<StageState> advanceWaiting(StageStateRecord state) {
        if (state.key().stageIid() == 1) {
            return start(state.key(), state, StageFate.FINE);
        }
        var prev = store.find(state.key().toPrev());
        if (prev == null) {
            return LifecycleErrors.LIFECYCLE_STAGE_NOT_FOUND.response(
                    "Stage state not found: {0}", state.key().toPrev()
            );
        }
        var ready = switch (prev.status()) {
            case WAITING, RUNNING -> {
                log.warn(
                        "[Workflow] Stage blocked: prev stage not terminal stage={} prev={} prevStatus={}",
                        state.key(), prev.key(), prev.status()
                );
                yield false;
            }
            case SUCCESS, FAILED, SKIPPED, CANCELED, CANCELING -> true;
        };
        if (!ready) {
            return LifecycleErrors.LIFECYCLE_STAGE_NOT_READY.response(
                    "Stage is not ready: previous stage {0} is still {1}", prev.key(), prev.status()
            );
        }
        var inherited = prev.value().fate();
        return start(state.key(), state, inherited);
    }

    private IResponse<StageState> complete(StageStateRecord stage, StageFate fate) {
        return complete(stage, fate, null);
    }

    private IResponse<StageState> complete(StageStateRecord stage, StageFate fate, @Nullable StageStatus forcedStatus) {
        var stub = stage.key();
        if (stage.isTerminal()) {
            return IResponse.ok(stage.value());
        }
        var combined = stage.value().combineFate(fate);
        var next = combined.withStatus(nvl(forcedStatus, combined.fate()::toCompleteStatus));
        var rev = store.cas(stub, next, stage.revision());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Stage complete CAS conflict stage={} expectedRev={} status={}",
                    stub, stage.revision(), next.status());
            return LifecycleErrors.LIFECYCLE_STAGE_CAS_FAILED.casFailed(stub);
        }
        log.info("[Workflow] Stage completed stage={} status={}", stub, next.status());
        return IResponse.ok(next);
    }

    private static boolean allSkipped(List<JobStateRecord> jobs) {
        return !jobs.isEmpty() && jobs.stream()
                .allMatch(job -> job.value().status() == JobAttemptStatus.SKIPPED);
    }

    private boolean dispatch(StageStub stub, List<JobStateRecord> jobs) {
        var stage = store.find(stub);
        if (stage == null) {
            log.warn("[Workflow] Job dispatch skipped: state missing stage={}", stub);
            return true;
        }
        if (stage.status() != StageStatus.RUNNING) {
            log.warn("[Workflow] Job dispatch skipped: stage not running stage={} stageStatus={}",
                    stub, stage.status());
            return true;
        }
        if (jobs.isEmpty()) {
            complete(stage, StageFate.FINE);
            return true;
        }
        return jobLifecycle.dispatchInStage(stub, stage.value().fate(), jobs);
    }

    private IResponse<StageState> start(StageStub stub, StageStateRecord prev, StageFate fate) {
        if (prev.status() != StageStatus.WAITING) {
            log.debug("[Workflow] Stage activation skipped: status not WAITING stage={} status={}",
                    stub, prev.status());
            return LifecycleErrors.LIFECYCLE_STAGE_STATE_CONFLICT.response(
                    "Stage state conflict: current status is {0}", prev.status()
            );
        }
        var next = prev.value()
                .withStatus(StageStatus.RUNNING)
                .combineFate(fate);
        var rev = store.cas(stub, next, prev.revision());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Stage activation CAS conflict stage={} expectedRev={} fate={}",
                    stub, prev.revision(), fate);
            return LifecycleErrors.LIFECYCLE_STAGE_CAS_FAILED.casFailed(stub);
        }
        log.info("[Workflow] Stage activated stage={} fate={}", stub, fate);
        var jobs = jobStore.listIn(stub);
        dispatch(stub, jobs);
        return IResponse.ok(next);
    }

    private IResponse<Void> combineFate(StageStateRecord stage, StageFate to) {
        var next = stage.value().combineFate(to);
        if (next == stage.value()) {
            return IResponse.ok();
        }
        var rev = store.cas(stage.key(), next, stage.revision());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Stage fate escalation CAS conflict stage={} from={} to={} expectedRev={}",
                    stage.key(), stage.value().fate(), to, stage.revision());
            return LifecycleErrors.LIFECYCLE_STAGE_CAS_FAILED.casFailed(stage.key());
        }
        log.info("[Workflow] Stage fate escalated stage={} from={} to={}", stage.key(), stage.value().fate(), to);
        return IResponse.ok();
    }

    public IResponse<Void> resetForRetry(PipelineStub pipe, int fromIid) {
        var stages = store.listIn(pipe);
        if (stages.isEmpty()) {
            return IResponse.ok();
        }
        var nextStates = new ArrayList<StageStateRecord>(stages.size());
        for (var entry : stages) {
            if (entry.key().stageIid() < fromIid) {
                continue;
            }
            var fate = JobsEvaluation.evaluate(jobStore.listIn(entry.key())).toFate();
            nextStates.add(entry.withValue(
                    entry.value()
                            .withStatus(StageStatus.WAITING)
                            .withFate(fate)
            ));
        }

        if (nextStates.isEmpty()) {
            return IResponse.ok();
        }

        var rev = store.casBatch(nextStates);
        if (rev.isEmpty()) {
            log.info("[Workflow] Batch reset stages to WAITING CAS conflict pipeline={} from={}", pipe, fromIid);
            return LifecycleErrors.LIFECYCLE_STAGE_CAS_FAILED.casFailed(pipe);
        }

        log.info("[Workflow] Stages reset to WAITING pipeline={} from={} count={}", pipe, fromIid, nextStates.size());
        return IResponse.ok();
    }

}
