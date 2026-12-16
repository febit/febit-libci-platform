/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.common.etcd.store.KVRecord;
import org.febit.common.etcd.store.SidePut;
import org.febit.lang.util.Lists;
import org.febit.lang.util.Maps;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.LifecycleErrors;
import org.febit.libci.platform.workflow.LifecycleResult;
import org.febit.libci.platform.workflow.component.JobPolicy;
import org.febit.libci.platform.workflow.contract.model.ClaimedJob;
import org.febit.libci.platform.workflow.contract.model.JobClaimResult;
import org.febit.libci.platform.workflow.contract.model.JobReport;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.store.LifecycleStateStore;

import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.febit.libci.platform.workflow.LifecycleResult.failed;
import static org.febit.libci.platform.workflow.LifecycleResult.ok;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class JobLifecycle {

    private final LifecycleStateStore store;

    private final StateEnricher enricher;
    private final LifecycleSupport support;

    private JobStateRecord require(JobAttemptStub attempt) {
        var result = store.find(attempt);
        if (result == null) {
            throw LifecycleErrors.LIFECYCLE_JOB_NOT_FOUND.exception("Job state not found: {0}", attempt);
        }
        return result;
    }

    private void dispatch(DispatchContext context, JobStateRecord job) {
        var prev = job.value();
        var status = prev.status();
        if (prev.isSkippable() && prev.when().shouldSkipByFate(context.fate())) {
            var next = enricher.onSkip(prev, "Skipped by stage fate=" + context.fate());
            context.add(Dispatch.of(Dispatch.Kind.SKIP, job, next), true);
            return;
        }

        if (status == JobAttemptStatus.FAILED && prev.shouldRetry()) {
            var next = enricher.onSchedule(JobState.createRetry(prev));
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
                context.add(Dispatch.of(Dispatch.Kind.SCHEDULE, job, enricher.onSchedule(prev)), false);
                return;
            }
            var delayed = Dispatch.of(
                    Dispatch.Kind.DELAYED,
                    job,
                    enricher.onDelay(prev, Instant.now().plus(delay))
            );
            context.add(delayed, false);
            return;
        }

        var dispatch = Dispatch.of(
                Dispatch.Kind.SCHEDULE, job,
                prev.needsManualConfirm()
                        ? enricher.onManual(prev)
                        : enricher.onSchedule(prev)
        );
        context.add(dispatch, false);
    }

    void dispatchInStage(StageStub stage, StageFate fate, List<JobStateRecord> jobs) {
        if (jobs.isEmpty()) {
            log.debug("[Workflow] Job dispatch skipped: no jobs stage={}", stage);
            return;
        }

        var context = new DispatchContext(fate, new JobChanges(store));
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

        var rev = store.commit(changes.puts());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Job dispatch CAS conflict stage={}", stage);
            return;
        }
        log.info("[Workflow] Job dispatch applied jobs={} stage={}", transitions.size(), stage);

        transitions.stream()
                .filter(Dispatch::isDelayed)
                .map(Dispatch::next)
                .forEach(j -> support.delay(j.attempt(), j.value().delayedUntil()));
    }

    LifecycleResult<List<JobStateRecord>> batchInitialRetry(List<JobStateRecord> jobs) {
        if (jobs.isEmpty()) {
            return ok();
        }
        var changes = new JobChanges(store);
        for (var job : jobs) {
            changes.add(JobStateRecord.of(job.key(), JobState.createRetry(job.value()), job.revision()), true);
        }

        store.initRetry(Lists.collect(changes.states(), JobStateRecord::value));
        var rev = store.commit(changes.puts());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Batch retry CAS conflict, retry aborted pipeline={} jobs={}",
                    jobs.getFirst().key().pipeline(), jobs.size());
            return failed(LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED,
                    "Concurrent modification detected: {0}", jobs.getFirst().key());
        }

        return ok(Lists.collect(changes.states(), state -> state.withRevision(rev.getAsLong())));
    }

    LifecycleResult<Void> recoverSkippedForRetry(PipelineStub stub, int fromStageIid) {
        var jobs = store.jobsIn(stub);
        if (jobs.isEmpty()) {
            return ok();
        }
        var changes = new JobChanges(store);
        for (var job : jobs) {
            if (job.key().stageIid() < fromStageIid) {
                continue;
            }
            var prev = job.value();
            if (prev.status() != JobAttemptStatus.SKIPPED) {
                continue;
            }
            changes.add(JobStateRecord.of(job.key(), enricher.onRecoverSkipped(prev), job.revision()), true);
        }
        if (changes.isEmpty()) {
            return ok();
        }

        var rev = store.commit(changes.puts());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Batch recover skipped jobs CAS conflict pipeline={} from={}", stub, fromStageIid);
            return failed(LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED,
                    "Concurrent modification detected: {0}", stub);
        }

        log.info(
                "[Workflow] Jobs recovered (skipped->created) pipeline={} from={} count={}",
                stub, fromStageIid, changes.size()
        );
        return ok();
    }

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

        var next = enricher.onClaim(job.value(), runner);

        var rev = store.commit(store.buildChange(job.key(), next, job.revision()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Job claim CAS conflict attempt={}", attempt);
            return JobClaimResult.Rejected.CAS_CONFLICT;
        }

        return ClaimedJob.of(job.key(), next, rev.getAsLong());
    }

    public LifecycleResult<Void> confirmManual(JobAttemptStub stub) {
        var job = require(stub);
        var prev = job.value();
        if (!prev.isAwaitingManualConfirm()) {
            return failed(LifecycleErrors.LIFECYCLE_JOB_DISALLOWED_BY_STATE,
                    "Operation not allowed in the job's current state: {0}", prev.status());
        }
        var next = enricher.onManualConfirm(prev);
        var rev = store.commit(store.buildChange(job.key(), next, job.revision()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Manual confirm CAS conflict attempt={}", stub);
            return failed(LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED,
                    "Concurrent modification detected: {0}", stub);
        }
        log.info("[Workflow] Manual job confirmed attempt={}", stub);
        return ok();
    }

    public LifecycleResult<Void> promoteDelayed(JobAttemptStub stub) {
        var job = require(stub);
        if (job.status() != JobAttemptStatus.DELAYED) {
            log.warn("[Workflow] Job promote skipped: status not DELAYED attempt={} status={}",
                    stub, job.status());
            return failed(LifecycleErrors.LIFECYCLE_JOB_STATE_CONFLICT,
                    "Job state conflict: current status is {0}", job.status());
        }
        var next = enricher.onSchedule(job.value());
        var rev = store.commit(store.buildChange(job.key(), next, job.revision()));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Job promote CAS conflict attempt={}", stub);
            return failed(LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED,
                    "Concurrent modification detected: {0}", stub);
        }
        log.info("[Workflow] Job promoted to SCHEDULED attempt={}", stub);
        return ok();
    }

    public LifecycleResult<Void> complete(JobReport report) {
        var attempt = report.stub();
        var job = require(attempt);
        var prev = job.value();
        if (prev.status().isTerminal()) {
            log.debug("[Workflow] Job already completed attempt={} status={}", attempt, prev.status());
            return ok();
        }

        var target = report.status();
        var result = resolveResult(prev.jobId(), target, report);
        var next = enricher.onReportTerminal(prev, target, result, report.completedAt());

        var changes = new JobChanges(store)
                .add(JobStateRecord.of(job.key(), next, job.revision()), !next.shouldRetry());

        var rev = store.commit(changes.puts());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Job complete CAS conflict attempt={}", attempt);
            return failed(LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED,
                    "Concurrent modification detected: {0}", attempt);
        }

        log.info(
                "[Workflow] Job completed attempt={} status={} exit={} reason={} traceSize={}",
                attempt, next.status(), report.exitCode(), report.failureReason(), report.traceSizeBytes()
        );
        return ok();
    }

    private JobState.Result resolveResult(Long jobId, JobAttemptStatus target, JobReport report) {
        var attrs = store.requireJobAttrs(jobId);
        var builder = JobState.Result.builder()
                .checksum(report.traceChecksum())
                .sizeBytes(report.traceSizeBytes())
                .exitCode(report.exitCode())
                .failureReason(report.failureReason());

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
                 DELAYED -> throw new IllegalStateException("Job is not terminal, status=" + report.status());
        };
        builder.failureAllowed(failureAllowed);
        builder.shouldRetry(JobPolicy.shouldRetry(report, attrs, failureAllowed));
        return builder.build();
    }

    private JobState cancelNext(JobState prev, String reason) {
        return prev.status() == JobAttemptStatus.RUNNING
                ? enricher.onCanceling(prev)
                : enricher.onCanceled(prev, reason);
    }

    public LifecycleResult<Void> cancel(JobAttemptStub attempt, String reason) {
        var job = require(attempt);
        var prev = job.value();
        if (!prev.isCancelable()) {
            return failed(LifecycleErrors.LIFECYCLE_JOB_DISALLOWED_BY_STATE,
                    "Operation not allowed in the job's current state: {0}", prev.status());
        }
        var next = cancelNext(prev, reason);
        var changes = new JobChanges(store)
                .add(JobStateRecord.of(job.key(), next, job.revision()), next.isTerminal());

        var rev = store.commit(changes.puts());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Job cancel CAS conflict attempt={}", attempt);
            return failed(LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED,
                    "Concurrent modification detected: {0}", attempt);
        }
        log.info("[Workflow] Job canceled attempt={}", attempt);
        return ok();
    }

    LifecycleResult<Void> cancelByStage(StageStub stage, String reason) {
        var jobs = store.jobsIn(stage);
        var changes = new JobChanges(store);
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
        var rev = store.commit(changes.puts());
        if (rev.isEmpty()) {
            log.debug("[Workflow] Cancel jobs CAS conflict stage={}", stage);
            return failed(LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED,
                    "Concurrent modification detected: {0}", stage);
        }
        log.info("[Workflow] Jobs canceled stage={} count={}", stage, changes.size());
        return ok();
    }

    private boolean isDependenciesSatisfied(JobStateRecord job) {
        var relations = job.value().dependencies();
        if (relations.isEmpty()) {
            return true;
        }
        var mapped = Maps.mapping(
                store.relationsIn(job.key()),
                r -> r.key().depJobIid(),
                KVRecord::value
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
    @lombok.RequiredArgsConstructor
    static class JobChanges {
        private final LifecycleStateStore store;

        @Getter
        private final List<SidePut<?, ?>> puts = new ArrayList<>();
        @Getter
        private final List<JobStateRecord> states = new ArrayList<>();

        JobChanges add(JobStateRecord next, boolean writeRelations) {
            states.add(next);
            puts.add(store.buildChange(next.key(), next.value(), next.revision()));
            if (writeRelations) {
                puts.addAll(store.buildRelationsChange(next.key(), next.value(), next.value().dependents()));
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

    @lombok.Getter
    @Accessors(fluent = true)
    @lombok.RequiredArgsConstructor
    static class DispatchContext {
        private final StageFate fate;
        private final JobChanges changes;
        private final List<Dispatch> transitions = new ArrayList<>();

        void add(Dispatch transition, boolean writeRelations) {
            transitions.add(transition);
            changes.add(transition.next(), writeRelations);
        }
    }

    record Dispatch(
            Kind kind,
            JobStateRecord next
    ) {

        enum Kind {
            SCHEDULE,
            SKIP,
            RETRY,
            DELAYED
        }

        static Dispatch of(Kind kind, JobStateRecord prev, JobState next) {
            return new Dispatch(kind, JobStateRecord.of(prev.key(), next, prev.revision()));
        }

        boolean isRetry() {
            return kind == Kind.RETRY;
        }

        boolean isDelayed() {
            return kind == Kind.DELAYED;
        }
    }

}
