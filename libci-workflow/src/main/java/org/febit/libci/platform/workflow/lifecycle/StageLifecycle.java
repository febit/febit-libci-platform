/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.common.etcd.store.SidePut;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.model.LifecycleErrors;
import org.febit.libci.platform.workflow.model.LifecycleResult;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.StageStateRecord;
import org.febit.libci.platform.workflow.store.LifecycleStateStore;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static org.febit.libci.platform.workflow.model.LifecycleResult.failed;
import static org.febit.libci.platform.workflow.model.LifecycleResult.ok;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class StageLifecycle {

    private final LifecycleStateStore store;
    private final JobLifecycle jobLifecycle;

    private final StateEnricher enricher;

    private final LifecycleSupport support;

    public LifecycleResult<StageState> advance(StageStub stub) {
        return support.withRetry(stub, this::advanceOnce);
    }

    public LifecycleResult<StageCancel> prepareCancel(StageStub stub) {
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
        var next = enricher.advance(prev.value(), StageStatus.CANCELING, StageFate.CANCEL);
        return ok(new StageCancel(prev, next, store.buildChange(stub, next, prev.revision())));
    }

    LifecycleResult<StageState> advanceOnce(StageStub stub) {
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

    private LifecycleResult<StageState> advanceRunning(StageStateRecord stage) {
        var stub = stage.key();
        var jobs = store.jobsIn(stub);
        var evaluation = JobsEvaluation.evaluate(jobs);
        if (evaluation.allFinalTerminal()) {
            return complete(stage, evaluation.toFate(), evaluation.allSkipped() ? StageStatus.SKIPPED : null);
        }
        var marked = escalateFate(stage, evaluation.toFate());
        if (!marked.isOk()) {
            return marked.propagate();
        }
        dispatch(stage.key(), jobs);
        return ok(stage.value());
    }

    private LifecycleResult<Void> escalateFate(StageStateRecord stage, StageFate to) {
        var current = stage.value().fate();
        var merged = current.merge(to);
        if (merged == current) {
            return ok();
        }
        var next = enricher.advance(stage.value(), StageStatus.RUNNING, merged);
        var rev = store.commit(store.buildChange(stage.key(), next, stage.revision()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Stage fate escalation CAS conflict stage={} from={} to={} expectedRev={}",
                    stage.key(), stage.value().fate(), to, stage.revision());
            return failed(LifecycleErrors.LIFECYCLE_STAGE_CAS_FAILED,
                    "Concurrent modification detected: {0}", stage.key());
        }
        log.info("[Workflow] Stage fate escalated stage={} from={} to={}", stage.key(), stage.value().fate(), to);
        return ok();
    }

    private LifecycleResult<StageState> advanceCanceling(StageStateRecord state) {
        var jobs = store.jobsIn(state.key());
        var evaluation = JobsEvaluation.evaluate(jobs);
        if (evaluation.allFinalTerminal()) {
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

    private LifecycleResult<StageState> advanceWaiting(StageStateRecord state) {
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

    private LifecycleResult<StageState> complete(StageStateRecord stage, StageFate fate) {
        return complete(stage, fate, null);
    }

    private LifecycleResult<StageState> complete(
            StageStateRecord stage, StageFate fate, @Nullable StageStatus forcedStatus
    ) {
        var stub = stage.key();
        if (stage.isTerminal()) {
            return ok(stage.value());
        }
        var mergedFate = stage.value().fate().merge(fate);
        var target = forcedStatus != null ? forcedStatus : mergedFate.toCompleteStatus();
        var next = enricher.advance(stage.value(), target, mergedFate);
        var rev = store.commit(store.buildChange(stub, next, stage.revision()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Stage complete CAS conflict stage={} expectedRev={} status={}",
                    stub, stage.revision(), next.status());
            return failed(LifecycleErrors.LIFECYCLE_STAGE_CAS_FAILED,
                    "Concurrent modification detected: {0}", stub);
        }
        log.info("[Workflow] Stage completed stage={} status={}", stub, next.status());
        return ok(next);
    }

    private void dispatch(StageStub stub, List<JobStateRecord> jobs) {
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

    private LifecycleResult<StageState> start(StageStub stub, StageStateRecord prev, StageFate fate) {
        if (prev.status() != StageStatus.WAITING) {
            log.debug("[Workflow] Stage activation skipped: status not WAITING stage={} status={}",
                    stub, prev.status());
            return failed(LifecycleErrors.LIFECYCLE_STAGE_STATE_CONFLICT,
                    "Stage state conflict: current status is {0}", prev.status());
        }
        var current = prev.value().fate();
        var merged = current.merge(fate);
        var next = enricher.advance(prev.value(), StageStatus.RUNNING, merged);
        var rev = store.commit(store.buildChange(stub, next, prev.revision()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Stage activation CAS conflict stage={} expectedRev={} fate={}",
                    stub, prev.revision(), fate);
            return failed(LifecycleErrors.LIFECYCLE_STAGE_CAS_FAILED,
                    "Concurrent modification detected: {0}", stub);
        }
        log.info("[Workflow] Stage activated stage={} fate={}", stub, fate);
        var jobs = store.jobsIn(stub);
        dispatch(stub, jobs);
        return ok(next);
    }

    public LifecycleResult<Void> resetForRetry(PipelineStub pipe, int fromIid) {
        var stages = store.stagesIn(pipe);
        if (stages.isEmpty()) {
            return ok();
        }
        var nextStates = new ArrayList<StageStateRecord>(stages.size());
        for (var entry : stages) {
            if (entry.key().stageIid() < fromIid) {
                continue;
            }
            var fate = JobsEvaluation.evaluate(store.jobsIn(entry.key())).toFate();
            nextStates.add(entry.withValue(enricher.advance(entry.value(), StageStatus.WAITING, fate)));
        }

        if (nextStates.isEmpty()) {
            return ok();
        }

        var rev = store.commit(Lists.collect(nextStates,
                t -> store.buildChange(t.key(), t.value(), t.revision())));
        if (rev.isEmpty()) {
            log.info("[Workflow] Batch reset stages to WAITING CAS conflict pipeline={} from={}", pipe, fromIid);
            return failed(LifecycleErrors.LIFECYCLE_STAGE_CAS_FAILED,
                    "Concurrent modification detected: {0}", pipe);
        }

        log.info("[Workflow] Stages reset to WAITING pipeline={} from={} count={}", pipe, fromIid, nextStates.size());
        return ok();
    }

    public record StageCancel(
            StageStateRecord prev,
            StageState next,
            SidePut<StageStub, StageState> side
    ) {
    }

}
