/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;
import org.febit.lang.util.Lists;
import org.febit.lang.util.Maps;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.contract.model.ClaimedJob;
import org.febit.libci.platform.workflow.contract.model.JobClaimResult;
import org.febit.libci.platform.workflow.contract.model.JobReport;
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.state.JobStateCell;
import org.febit.libci.platform.workflow.contract.state.JobStateSpec;
import org.febit.libci.platform.workflow.contract.state.PipelineStateSpec;
import org.febit.libci.platform.workflow.contract.state.Result;
import org.febit.libci.platform.workflow.contract.state.StageStateSpec;
import org.febit.libci.platform.workflow.contract.store.Change;
import org.febit.libci.platform.workflow.contract.store.LifecycleStore;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.febit.libci.platform.workflow.contract.model.LifecycleResult.failed;
import static org.febit.libci.platform.workflow.contract.model.LifecycleResult.ok;

@Slf4j
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class JobLifecycleImpl<
        P extends PipelineStateSpec,
        S extends StageStateSpec,
        J extends JobStateSpec> implements JobLifecycle<P, S, J> {

    private final LifecycleStore<P, S, J> store;

    private final StateTransitions<P, S, J> transitions;
    private final DelayScheduler delayScheduler;

    private JobStateCell<J> require(JobAttemptStub attempt) {
        var result = store.find(attempt);
        if (result == null) {
            throw LifecycleErrors.LIFECYCLE_JOB_NOT_FOUND.exception("Job state not found: {0}", attempt);
        }
        return result;
    }

    private void dispatch(DispatchContext context, JobStateCell<J> job) {
        var prev = job.value();
        var status = prev.status();
        if (prev.isSkippable() && prev.when().shouldSkipByFate(context.fate())) {
            var next = transitions.onSkip(prev, "Skipped by stage fate=" + context.fate());
            context.add(Dispatch.of(Dispatch.Kind.SKIP, job, next), true);
            return;
        }

        if (status == JobAttemptStatus.FAILED && prev.shouldRetry()) {
            var next = transitions.onSchedule(transitions.onRetry(prev));
            context.add(Dispatch.of(Dispatch.Kind.RETRY, job, next), true);
            return;
        }

        if (status != JobAttemptStatus.CREATED) {
            return;
        }
        if (!isDependenciesSatisfied(job)) {
            return;
        }

        if (prev.when().isDelayed()) {
            var delay = prev.delayDuration();
            if (delay == null || !delay.isPositive()) {
                context.add(Dispatch.of(Dispatch.Kind.SCHEDULE, job, transitions.onSchedule(prev)), false);
                return;
            }
            var delayed = Dispatch.of(
                    Dispatch.Kind.DELAY,
                    job,
                    transitions.onDelay(prev, Instant.now().plus(delay))
            );
            context.add(delayed, false);
            return;
        }

        var dispatch = Dispatch.of(
                Dispatch.Kind.SCHEDULE, job,
                prev.needsManualConfirm()
                        ? transitions.onManual(prev)
                        : transitions.onSchedule(prev)
        );
        context.add(dispatch, false);
    }

    void dispatchInStage(StageStub stage, StageFate fate, List<? extends JobStateCell<J>> jobs) {
        if (jobs.isEmpty()) {
            log.debug("[Workflow] Job dispatch skipped: no jobs stage={}", stage);
            return;
        }

        var context = new DispatchContext(fate, new JobChanges<>(store));
        for (var job : jobs) {
            dispatch(context, job);
        }

        var transitions = context.transitions();
        if (transitions.isEmpty()) {
            log.debug("[Workflow] Job dispatch skipped: no transition stage={}", stage);
            return;
        }

        var scheduled = 0;
        for (var transition : transitions) {
            if (transition.kind() == Dispatch.Kind.SCHEDULE) {
                scheduled++;
                continue;
            }
            log.debug("[Workflow] Job dispatch planned kind={} job={} stage={}",
                    transition.kind(), transition.next().key(), stage);
        }
        if (scheduled > 0) {
            log.debug("[Workflow] Job dispatch planned kind=SCHEDULE jobs={} stage={}", scheduled, stage);
        }

        var changes = context.changes();
        store.initRetry(
                transitions.stream()
                        .filter(Dispatch::isRetry)
                        .map(tran -> tran.next().value())
                        .toList()
        );

        var rev = store.commit(changes.writes());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Job dispatch CAS conflict stage={}", stage);
            return;
        }
        log.info("[Workflow] Job dispatch applied jobs={} stage={}", transitions.size(), stage);

        transitions.stream()
                .filter(Dispatch::isDelayed)
                .map(Dispatch::next)
                .forEach(j -> delayScheduler.delay(j.attempt(), j.value().delayedUntil()));
    }

    LifecycleResult<List<JobStateCell<J>>> batchInitialRetry(List<? extends JobStateCell<J>> jobs) {
        if (jobs.isEmpty()) {
            return ok();
        }
        var changes = new JobChanges<>(store);
        for (var job : jobs) {
            changes.add(job.withValue(transitions.onRetry(job.value())), true);
        }

        store.initRetry(Lists.collect(changes.states(), s -> s.value()));
        var rev = store.commit(changes.writes());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Batch retry CAS conflict, retry aborted pipeline={} jobs={}",
                    jobs.getFirst().key().pipeline(), jobs.size());
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(jobs.getFirst().key());
        }

        return ok(Lists.collect(changes.states(), state -> state.withVersion(rev.getAsLong())));
    }

    LifecycleResult<Void> recoverSkippedForRetry(PipelineStub stub, int fromStageIid) {
        var jobs = store.jobsIn(stub);
        if (jobs.isEmpty()) {
            return ok();
        }
        var changes = new JobChanges<>(store);
        for (var job : jobs) {
            if (job.key().stageIid() < fromStageIid) {
                continue;
            }
            var prev = job.value();
            if (prev.status() != JobAttemptStatus.SKIPPED) {
                continue;
            }
            changes.add(job.withValue(transitions.onRecoverSkipped(prev)), true);
        }
        if (changes.isEmpty()) {
            return ok();
        }

        var rev = store.commit(changes.writes());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Batch recover skipped jobs CAS conflict pipeline={} from={}", stub, fromStageIid);
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(stub);
        }

        log.info(
                "[Workflow] Jobs recovered (skipped->created) pipeline={} from={} count={}",
                stub, fromStageIid, changes.size()
        );
        return ok();
    }

    @Override
    public JobClaimResult claim(JobAttemptStub attempt, RunnerStub runner) {
        var job = store.find(attempt);
        if (job == null) {
            log.debug("[Workflow] Job claim skipped: state missing attempt={}", attempt);
            return JobClaimResult.Rejected.NOT_FOUND;
        }

        if (!job.isScheduled()) {
            log.debug("[Workflow] Job claim skipped: state not claimable job={} status={}", job.key(), job.status());
            return JobClaimResult.Rejected.NOT_SCHEDULED;
        }

        var next = transitions.onClaim(job.value(), runner);

        var rev = store.commit(Change.cas(job.key(), next, job.version()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Job claim CAS conflict attempt={}", attempt);
            return JobClaimResult.Rejected.CAS_CONFLICT;
        }

        return new ClaimedJob<>(job.key(), next, rev.getAsLong());
    }

    @Override
    public LifecycleResult<Void> confirmManual(JobAttemptStub attempt) {
        var job = require(attempt);
        var prev = job.value();
        if (!prev.isAwaitingManualConfirm()) {
            return failed(LifecycleErrors.LIFECYCLE_JOB_DISALLOWED_BY_STATE,
                    "Operation not allowed in the job's current state: {0}", prev.status());
        }
        var next = transitions.onManualConfirm(prev);
        var rev = store.commit(Change.cas(job.key(), next, job.version()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Manual confirm CAS conflict attempt={}", attempt);
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(attempt);
        }
        log.info("[Workflow] Manual job confirmed attempt={}", attempt);
        return ok();
    }

    @Override
    public LifecycleResult<Void> promoteDelayed(JobAttemptStub attempt) {
        var job = require(attempt);
        if (job.status() != JobAttemptStatus.DELAYED) {
            log.warn("[Workflow] Job promote skipped: status not DELAYED attempt={} status={}",
                    attempt, job.status());
            return failed(LifecycleErrors.LIFECYCLE_JOB_STATE_CONFLICT,
                    "Job state conflict: current status is {0}", job.status());
        }
        var next = transitions.onSchedule(job.value());
        var rev = store.commit(Change.cas(job.key(), next, job.version()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Job promote CAS conflict attempt={}", attempt);
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(attempt);
        }
        log.info("[Workflow] Job promoted to SCHEDULED attempt={}", attempt);
        return ok();
    }

    @Override
    public LifecycleResult<Void> complete(JobReport report) {
        var attempt = report.stub();
        var job = require(attempt);
        var prev = job.value();
        if (prev.status().isTerminal()) {
            log.debug("[Workflow] Job already completed attempt={} status={}", attempt, prev.status());
            return ok();
        }

        var target = report.status();
        var result = resolveResult(prev.jobId(), report);
        var next = transitions.onReportTerminal(prev, target, result, report.completedAt());

        var changes = new JobChanges<>(store)
                .add(job.withValue(next), !next.shouldRetry());

        var rev = store.commit(changes.writes());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Job complete CAS conflict attempt={}", attempt);
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(attempt);
        }

        log.info(
                "[Workflow] Job completed attempt={} status={} exit={} reason={} traceSize={}",
                attempt, next.status(), report.exitCode(), report.failureReason(), report.traceSizeBytes()
        );
        return ok();
    }

    private Result resolveResult(Long jobId, JobReport report) {
        var attrs = store.requireJobAttrs(jobId);
        var target = report.status();
        var failureAllowed = switch (target) {
            case SUCCESS, SKIPPED, CANCELED -> false;
            case FAILED -> JobPolicy.isAllowableFailure(attrs, report.exitCode());
            case CREATED,
                 MANUAL,
                 PREPARING,
                 SCHEDULED,
                 RUNNING,
                 CANCELING,
                 PENDING,
                 DELAYED -> throw new IllegalStateException("Job is not terminal, status=" + target);
        };
        return Result.of(
                failureAllowed,
                JobPolicy.shouldRetry(report, attrs, failureAllowed),
                report.exitCode(),
                report.failureReason(),
                report.traceChecksum(),
                report.traceSizeBytes()
        );
    }

    private J cancelNext(J prev, String reason) {
        return prev.status() == JobAttemptStatus.RUNNING
                ? transitions.onCanceling(prev)
                : transitions.onCanceled(prev, reason);
    }

    @Override
    public LifecycleResult<Void> cancel(JobAttemptStub attempt, String reason) {
        var job = require(attempt);
        var prev = job.value();
        if (!prev.isCancelable()) {
            return failed(LifecycleErrors.LIFECYCLE_JOB_DISALLOWED_BY_STATE,
                    "Operation not allowed in the job's current state: {0}", prev.status());
        }
        var next = cancelNext(prev, reason);
        var changes = new JobChanges<>(store)
                .add(job.withValue(next), next.isTerminal());

        var rev = store.commit(changes.writes());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Job cancel CAS conflict attempt={}", attempt);
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(attempt);
        }
        log.info("[Workflow] Job canceled attempt={}", attempt);
        return ok();
    }

    LifecycleResult<Void> cancelByStage(StageStub stage, String reason) {
        var jobs = store.jobsIn(stage);
        var changes = new JobChanges<>(store);
        for (var job : jobs) {
            var prev = job.value();
            if (!prev.isCancelable()) {
                continue;
            }
            var next = cancelNext(prev, reason);
            changes.add(job.withValue(next), next.isTerminal());
        }
        if (changes.isEmpty()) {
            return ok();
        }
        var rev = store.commit(changes.writes());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Cancel jobs CAS conflict stage={}", stage);
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(stage);
        }
        log.info("[Workflow] Jobs canceled stage={} count={}", stage, changes.size());
        return ok();
    }

    private boolean isDependenciesSatisfied(JobStateCell<J> job) {
        var relations = job.value().dependencies();
        if (relations.isEmpty()) {
            return true;
        }
        var mapped = Maps.mapping(
                store.relationsIn(job.key()),
                r -> r.key().depJobIid(),
                r -> r
        );
        for (var rel : relations) {
            var state = mapped.get(rel.dependsOn());
            if (state == null) {
                log.warn("[Workflow] Relation state not found job={} rel={}", job.key(), rel);
                return false;
            }
            if (!state.isSatisfied(rel)) {
                log.debug("[Workflow] Dependency not satisfied job={} rel={} state={}", job.key(), rel, state);
                return false;
            }
        }
        return true;
    }

    @Accessors(fluent = true)
    @RequiredArgsConstructor(access = AccessLevel.PACKAGE)
    static class JobChanges<
            P extends PipelineStateSpec,
            S extends StageStateSpec,
            J extends JobStateSpec> {
        private final LifecycleStore<P, S, J> store;

        @Getter
        private final List<Change<?, ?>> writes = new ArrayList<>();
        @Getter
        private final List<JobStateCell<J>> states = new ArrayList<>();

        JobChanges add(JobStateCell<J> next, boolean writeRelations) {
            states.add(next);
            writes.add(Change.cas(next.key(), next.value(), next.version()));
            if (writeRelations) {
                writes.addAll(store.relationChanges(next.key(), next.value()));
            }
            return this;
        }

        boolean isEmpty() {
            return states.isEmpty();
        }

        int size() {
            return states.size();
        }
    }

    @Getter
    @Accessors(fluent = true)
    @RequiredArgsConstructor(access = AccessLevel.PACKAGE)
    class DispatchContext {
        private final StageFate fate;
        private final JobChanges<P, S, J> changes;
        private final List<Dispatch<J>> transitions = new ArrayList<>();

        void add(Dispatch<J> transition, boolean writeRelations) {
            transitions.add(transition);
            changes.add(transition.next(), writeRelations);
        }
    }

    record Dispatch<J extends JobStateSpec>(
            Kind kind,
            JobStateCell<J> next
    ) {

        enum Kind {
            SCHEDULE,
            SKIP,
            RETRY,
            DELAY
        }

        static <J extends JobStateSpec> Dispatch<J> of(Kind kind, JobStateCell<J> prev, J next) {
            return new Dispatch<>(kind, prev.withValue(next));
        }

        boolean isRetry() {
            return kind == Kind.RETRY;
        }

        boolean isDelayed() {
            return kind == Kind.DELAY;
        }
    }

}
