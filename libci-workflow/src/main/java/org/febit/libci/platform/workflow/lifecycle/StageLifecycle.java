/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;
import org.febit.lang.util.Lists;

import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.state.JobStateCell;
import org.febit.libci.platform.workflow.contract.state.JobStateSpec;
import org.febit.libci.platform.workflow.contract.state.PipelineStateSpec;
import org.febit.libci.platform.workflow.contract.state.StageStateCell;
import org.febit.libci.platform.workflow.contract.state.StageStateSpec;
import org.febit.libci.platform.workflow.contract.store.Change;
import org.febit.libci.platform.workflow.contract.store.LifecycleStore;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static org.febit.libci.platform.workflow.contract.model.LifecycleResult.failed;
import static org.febit.libci.platform.workflow.contract.model.LifecycleResult.ok;

@Slf4j
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StageLifecycle<
        P extends PipelineStateSpec,
        S extends StageStateSpec,
        J extends JobStateSpec> {

    private final LifecycleStore<P, S, J> store;
    private final JobLifecycleImpl<P, S, J> jobLifecycle;

    private final StateTransitions<P, S, J> transitions;

    private final RetryExecutor retryExecutor;

    LifecycleResult<S> advance(StageStub stub) {
        return retryExecutor.withRetry(stub, this::advanceOnce);
    }

    LifecycleResult<StageCancel<S>> prepareCancel(StageStub stub) {
        var prev = store.find(stub);
        if (prev == null) {
            log.info("[Workflow] Cancel stage prepare skipped: stage cleaned stage={}", stub);
            return failed(LifecycleErrors.LIFECYCLE_STAGE_NOT_FOUND, "Stage state not found: {0}", stub);
        }
        if (prev.status() != StageStatus.RUNNING) {
            log.info("[Workflow] Cancel stage prepare rejected: not RUNNING stage={} status={}", stub, prev.status());
            return failed(LifecycleErrors.LIFECYCLE_STAGE_STATE_CONFLICT,
                    "Stage state conflict: current status is {0}", prev.status());
        }
        var next = transitions.advance(prev.value(), StageStatus.CANCELING, StageFate.CANCEL);
        return ok(new StageCancel(prev, next, Change.cas(stub, next, prev.version())));
    }

    LifecycleResult<S> advanceOnce(StageStub stub) {
        var state = store.find(stub);
        if (state == null) {
            log.debug("[Workflow] Stage advance skipped: state missing stage={}", stub);
            return failed(LifecycleErrors.LIFECYCLE_STAGE_NOT_FOUND, "Stage state not found: {0}", stub);
        }
        return switch (state.status()) {
            case WAITING -> advanceWaiting(state);
            case RUNNING -> advanceRunning(state);
            case CANCELING -> advanceCanceling(state);
            case SUCCESS, FAILED, CANCELED, SKIPPED -> ok(state.value());
        };
    }

    private LifecycleResult<S> advanceRunning(StageStateCell<S> stage) {
        var stub = stage.key();
        var jobs = store.jobsIn(stub);
        var evaluation = JobsEvaluation.of(jobs);
        if (evaluation.allSettled()) {
            return complete(stage, evaluation.toFate(), evaluation.allSkipped() ? StageStatus.SKIPPED : null);
        }
        var marked = escalateFate(stage, evaluation.toFate());
        if (!marked.isOk()) {
            return marked.propagate();
        }
        dispatch(stage.key(), jobs);
        return ok(stage.value());
    }

    private LifecycleResult<Void> escalateFate(StageStateCell<S> stage, StageFate to) {
        var current = stage.value().fate();
        var merged = current.merge(to);
        if (merged == current) {
            return ok();
        }
        var next = transitions.advance(stage.value(), StageStatus.RUNNING, merged);
        var rev = store.commit(Change.cas(stage.key(), next, stage.version()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Stage fate escalation CAS conflict stage={} from={} to={} expectedVersion={}",
                    stage.key(), stage.value().fate(), to, stage.version());
            return LifecycleErrors.LIFECYCLE_STAGE_CAS_FAILED.casFailed(stage.key());
        }
        log.info("[Workflow] Stage fate escalated stage={} from={} to={}", stage.key(), stage.value().fate(), to);
        return ok();
    }

    private LifecycleResult<S> advanceCanceling(StageStateCell<S> state) {
        var jobs = store.jobsIn(state.key());
        var evaluation = JobsEvaluation.of(jobs);
        if (evaluation.allSettled()) {
            // Fate stays CANCEL, but the reported status is SKIPPED.
            return complete(state, StageFate.CANCEL, evaluation.allSkipped() ? StageStatus.SKIPPED : null);
        }
        var canceled = jobLifecycle.cancelByStage(state.key(), "Pipeline is canceling");
        if (!canceled.isOk()) {
            log.info("[Workflow] Cancel jobs in canceling stage failed: stage={}", state.key());
            return canceled.propagate();
        }
        return ok(state.value());
    }

    private LifecycleResult<S> advanceWaiting(StageStateCell<S> state) {
        if (state.key().stageIid() == 1) {
            return start(state.key(), state, StageFate.FINE);
        }
        var prev = store.find(state.key().toPrev());
        if (prev == null) {
            return failed(LifecycleErrors.LIFECYCLE_STAGE_NOT_FOUND,
                    "Stage state not found: {0}", state.key().toPrev());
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
            return failed(LifecycleErrors.LIFECYCLE_STAGE_NOT_READY,
                    "Stage is not ready: previous stage {0} is still {1}", prev.key(), prev.status());
        }
        var inherited = prev.value().fate();
        return start(state.key(), state, inherited);
    }

    private LifecycleResult<S> complete(StageStateCell<S> stage, StageFate fate) {
        return complete(stage, fate, null);
    }

    private LifecycleResult<S> complete(
            StageStateCell<S> stage, StageFate fate, @Nullable StageStatus forcedStatus
    ) {
        var stub = stage.key();
        if (stage.isTerminal()) {
            return ok(stage.value());
        }
        var mergedFate = stage.value().fate().merge(fate);
        var target = forcedStatus != null ? forcedStatus : mergedFate.toCompleteStatus();
        var next = transitions.advance(stage.value(), target, mergedFate);
        var rev = store.commit(Change.cas(stub, next, stage.version()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Stage complete CAS conflict stage={} expectedVersion={} status={}",
                    stub, stage.version(), next.status());
            return LifecycleErrors.LIFECYCLE_STAGE_CAS_FAILED.casFailed(stub);
        }
        log.info("[Workflow] Stage completed stage={} status={}", stub, next.status());
        return ok(next);
    }

    private void dispatch(StageStub stub, List<? extends JobStateCell<J>> jobs) {
        var stage = store.find(stub);
        if (stage == null) {
            log.warn("[Workflow] Job dispatch skipped: state missing stage={}", stub);
            return;
        }
        if (stage.status() != StageStatus.RUNNING) {
            log.warn("[Workflow] Job dispatch skipped: stage not running stage={} stageStatus={}",
                    stub, stage.status());
            return;
        }
        if (jobs.isEmpty()) {
            complete(stage, StageFate.FINE);
            return;
        }
        jobLifecycle.dispatchInStage(stub, stage.value().fate(), jobs);
    }

    private LifecycleResult<S> start(StageStub stub, StageStateCell<S> prev, StageFate fate) {
        if (prev.status() != StageStatus.WAITING) {
            log.debug("[Workflow] Stage activation skipped: status not WAITING stage={} status={}",
                    stub, prev.status());
            return failed(LifecycleErrors.LIFECYCLE_STAGE_STATE_CONFLICT,
                    "Stage state conflict: current status is {0}", prev.status());
        }
        var current = prev.value().fate();
        var merged = current.merge(fate);
        var next = transitions.advance(prev.value(), StageStatus.RUNNING, merged);
        var rev = store.commit(Change.cas(stub, next, prev.version()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Stage activation CAS conflict stage={} expectedVersion={} fate={}",
                    stub, prev.version(), fate);
            return LifecycleErrors.LIFECYCLE_STAGE_CAS_FAILED.casFailed(stub);
        }
        log.info("[Workflow] Stage activated stage={} fate={}", stub, fate);
        var jobs = store.jobsIn(stub);
        dispatch(stub, jobs);
        return ok(next);
    }

    LifecycleResult<Void> resetForRetry(PipelineStub pipe, int fromIid) {
        var stages = store.stagesIn(pipe);
        if (stages.isEmpty()) {
            return ok();
        }
        var nextStates = new ArrayList<StageStateCell<S>>(stages.size());
        for (var entry : stages) {
            if (entry.key().stageIid() < fromIid) {
                continue;
            }
            var fate = JobsEvaluation.of(store.jobsIn(entry.key())).toFate();
            nextStates.add(entry.withValue(transitions.advance(entry.value(), StageStatus.WAITING, fate)));
        }

        if (nextStates.isEmpty()) {
            return ok();
        }

        var rev = store.commit(Lists.collect(nextStates,
                t -> Change.cas(t.key(), t.value(), t.version())));
        if (rev.isEmpty()) {
            log.info("[Workflow] Batch reset stages to WAITING CAS conflict pipeline={} from={}", pipe, fromIid);
            return LifecycleErrors.LIFECYCLE_STAGE_CAS_FAILED.casFailed(pipe);
        }

        log.info("[Workflow] Stages reset to WAITING pipeline={} from={} count={}", pipe, fromIid, nextStates.size());
        return ok();
    }

    record StageCancel<S extends StageStateSpec>(
            StageStateCell<S> prev,
            S next,
            Change<StageStub, S> side
    ) {
    }

}
