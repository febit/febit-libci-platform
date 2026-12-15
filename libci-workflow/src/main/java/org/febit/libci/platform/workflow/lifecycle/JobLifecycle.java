/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.common.etcd.store.KVRecord;
import org.febit.common.etcd.store.Put;
import org.febit.common.etcd.store.SidePut;
import org.febit.common.rabbit.delay.DelayMessage;
import org.febit.common.rabbit.delay.DelayQueuePublishException;
import org.febit.common.rabbit.delay.RabbitDelayQueue;
import org.febit.lang.jackson.JacksonUtils;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.util.Lists;
import org.febit.lang.util.Maps;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RelationStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.workflow.LifecycleErrors;
import org.febit.libci.platform.workflow.component.JobPolicy;
import org.febit.libci.platform.workflow.component.LifecycleMetrics;
import org.febit.libci.platform.workflow.config.LifecycleConst;
import org.febit.libci.platform.workflow.config.rabbit.DelayConfig;
import org.febit.libci.platform.workflow.contract.model.ClaimedJob;
import org.febit.libci.platform.workflow.contract.model.JobClaimResult;
import org.febit.libci.platform.workflow.contract.model.JobReport;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.RelationState;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.repository.JobPlanRepo;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.RelationStore;

import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.febit.lang.protocol.IResponse.ok;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class JobLifecycle {

    private final JobStore store;
    private final RelationStore relationStore;

    private final JobPlanRepo planRepo;
    private final JobAttemptRepo attemptRepo;

    private final LifecycleMetrics metrics;

    @Qualifier(DelayConfig.DELAY_QUEUE_BEAN_NAME)
    private final RabbitDelayQueue delayQueue;
    private final Actor actor;

    private static void buildRelationInitialSidePuts(
            JobStub job,
            List<JobRelation> relations,
            Consumer<SidePut<?, ?>> collector
    ) {
        for (var rel : relations) {
            var put = SidePut.of(
                    RelationStore.CODEC,
                    RelationStub.of(job, rel),
                    RelationState.ofInitial()
            );
            collector.accept(put);
        }
    }

    private static SidePut<?, ?>[] buildRelationSidePuts(
            JobStub job, JobState state, List<JobRelation> relations
    ) {
        SidePut<?, ?>[] puts = new SidePut[relations.size()];
        for (int i = 0; i < relations.size(); i++) {
            var rel = relations.get(i);
            puts[i] = SidePut.of(
                    RelationStore.CODEC,
                    RelationStub.of(job, rel),
                    RelationState.ofState(state)
            );
        }
        return puts;
    }

    private JobStateRecord require(JobAttemptStub attempt) {
        var result = store.find(attempt);
        if (result == null) {
            throw LifecycleErrors.LIFECYCLE_JOB_NOT_FOUND.exception("Job state not found: {0}", attempt);
        }
        return result;
    }

    IResponse<Void> initial(PipelineStub pipe) {
        var attempts = attemptRepo.list(pipe);
        if (attempts.isEmpty()) {
            log.debug("[Workflow] Job init skipped: no jobs");
            return ok();
        }

        var jobPlanIds = Lists.collect(attempts, JobAttemptPO::getJobPlanId);
        var plans = Maps.mapping(
                planRepo.listByIds(jobPlanIds),
                JobPlanPO::getIid
        );
        if (plans.size() != attempts.size()) {
            throw LifecycleErrors.LIFECYCLE_JOB_PLAN_INCONSISTENT.exception(
                    "Job plan data is inconsistent: {0}", pipe
            );
        }

        var transitions = Lists.collect(attempts, attempt -> Put.of(
                JobStub.of(attempt),
                JobState.of(plans.get(attempt.getJobIid()), attempt)
        ));

        var sides = new ArrayList<SidePut<?, ?>>();
        for (var tran : transitions) {
            buildRelationInitialSidePuts(tran.key(), tran.value().dependencies(), sides::add);
        }

        var rev = store.putBatch(transitions, sides.toArray(SidePut[]::new));
        if (rev.isEmpty()) {
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(pipe);
        }
        log.info("[Workflow] Batch initialized jobs={} relations={}", transitions.size(), sides.size());
        return ok();
    }

    private void dispatch(DispatchContext context, JobStateRecord job) {
        var prev = job.value();
        var status = prev.status();
        if (prev.isSkippable() && prev.when().shouldSkipByFate(context.fate())) {
            context.add(Dispatch.of(
                    Dispatch.Kind.SKIP, job,
                    prev.toSkipped("Skipped by stage fate=" + context.fate())
            ));
            return;
        }

        if (status == JobAttemptStatus.FAILED && prev.shouldRetry()) {
            buildRelationInitialSidePuts(job.key(), prev.dependents(), context::add);
            context.add(Dispatch.of(
                    Dispatch.Kind.RETRY, job,
                    JobState.createRetry(prev)
                            .toScheduled()
            ));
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
                context.add(Dispatch.of(Dispatch.Kind.SCHEDULE, job, prev.toScheduled()));
                return;
            }
            var delayed = Dispatch.of(
                    Dispatch.Kind.DELAYED,
                    job,
                    prev.toDelayed(Instant.now().plus(delay))
            );
            context.add(delayed);
            return;
        }

        var dispatch = Dispatch.of(
                Dispatch.Kind.SCHEDULE, job,
                prev.needsManualConfirm()
                        ? prev.toManual()
                        : prev.toScheduled()
        );
        context.add(dispatch);
    }

    boolean dispatchInStage(StageStub stage, StageFate fate, List<JobStateRecord> jobs) {
        if (jobs.isEmpty()) {
            log.debug("[Workflow] Job dispatch skipped: no jobs stage={}", stage);
            return false;
        }

        var context = new DispatchContext(fate);
        for (var job : jobs) {
            dispatch(context, job);
        }

        var transitions = context.transitions();
        if (transitions.isEmpty()) {
            log.debug("[Workflow] Job dispatch skipped: no transition stage={}", stage);
            return false;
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

        attemptRepo.createForRetry(
                transitions.stream()
                        .filter(Dispatch::isRetry)
                        .map(tran -> tran.next().value())
                        .toList()
        );

        var rev = store.casBatch(
                Lists.collect(transitions, Dispatch::next),
                context.sides().toArray(SidePut[]::new)
        );
        if (rev.isEmpty()) {
            log.debug("[Workflow] Job dispatch CAS conflict stage={}", stage);
            // A CAS conflict means concurrent progress, not a stall; reporting it as stalled would be wrong.
            return true;
        }
        log.info("[Workflow] Job dispatch applied jobs={} stage={}", transitions.size(), stage);

        transitions.stream()
                .filter(Dispatch::isDelayed)
                .map(Dispatch::next)
                .forEach(this::delay);

        return true;
    }

    private void delay(JobStateRecord job) {
        var attempt = job.attempt();
        var until = job.value().delayedUntil();
        if (until == null) {
            log.warn("[Workflow] Delayed job skipped: no delay duration attempt={}", attempt);
            return;
        }
        try {
            delayQueue.offer(DelayMessage.builder()
                    .routingKey(LifecycleConst.RoutingKeys.DELAYED_JOB)
                    .jsonContent(JacksonUtils.jsonify(attempt))
                    .deadline(until)
                    .build()
            );
            log.debug("[Workflow] Delayed job armed attempt={} until={}", attempt, until);
        } catch (DelayQueuePublishException e) {
            log.error("[Workflow] Failed to arm delayed job; only the stuck-delayed-job guard can resume it: attempt={}", attempt, e);
        }
    }

    IResponse<List<JobStateRecord>> batchInitialRetry(List<JobStateRecord> jobs) {
        if (jobs.isEmpty()) {
            return IResponse.ok();
        }
        record Transition(JobStub job, JobState next, Put<JobStub, JobState> put) {
        }

        var transitions = new ArrayList<Transition>(jobs.size());
        var sides = new ArrayList<SidePut<?, ?>>();
        for (var job : jobs) {
            var next = JobState.createRetry(job.value());
            buildRelationInitialSidePuts(job.key(), next.dependents(), sides::add);
            transitions.add(new Transition(job.key(), next, job.casTo(next)));
        }

        attemptRepo.createForRetry(Lists.collect(transitions, Transition::next));
        var rev = store.putBatch(
                Lists.collect(transitions, Transition::put),
                sides.toArray(SidePut[]::new)
        );
        if (rev.isEmpty()) {
            log.debug("[Workflow] Batch retry CAS conflict, retry aborted pipeline={} jobs={}",
                    jobs.getFirst().key().pipeline(), jobs.size());
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(jobs.getFirst().key());
        }

        metrics.jobs().manualRetried(transitions.size());
        var changed = new ArrayList<JobStateRecord>(jobs.size());
        for (var tran : transitions) {
            changed.add(JobStateRecord.of(tran.job, tran.next, rev.getAsLong()));
        }
        return ok(changed);
    }

    IResponse<Void> recoverSkippedForRetry(PipelineStub stub, int fromStageIid) {
        var jobs = store.listIn(stub);
        if (jobs.isEmpty()) {
            return IResponse.ok();
        }
        var transitions = new ArrayList<JobStateRecord>(jobs.size());
        var sides = new ArrayList<SidePut<?, ?>>();
        for (var job : jobs) {
            if (job.key().stageIid() < fromStageIid) {
                continue;
            }
            var prev = job.value();
            if (prev.status() != JobAttemptStatus.SKIPPED) {
                continue;
            }
            var next = prev.recoverSkipped();
            buildRelationInitialSidePuts(job.key(), next.dependents(), sides::add);
            transitions.add(JobStateRecord.of(job.key(), next, job.revision()));
        }
        if (transitions.isEmpty()) {
            return IResponse.ok();
        }

        var rev = store.casBatch(transitions, sides.toArray(SidePut[]::new));
        if (rev.isEmpty()) {
            log.debug("[Workflow] Batch recover skipped jobs CAS conflict pipeline={} from={}", stub, fromStageIid);
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(stub);
        }

        metrics.jobs().autoRetried(transitions.size());
        log.info(
                "[Workflow] Jobs recovered (skipped->created) pipeline={} from={} count={}",
                stub, fromStageIid, transitions.size()
        );
        return IResponse.ok();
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

        var next = job.value()
                .toBuilder()
                .runnerId(runner.id())
                .status(JobAttemptStatus.RUNNING)
                .startedAt(Instant.now())
                .build();

        var rev = store.cas(job, next);
        if (rev.isEmpty()) {
            log.debug("[Workflow] Job claim CAS conflict attempt={}", attempt);
            return JobClaimResult.Rejected.CAS_CONFLICT;
        }

        store.heartbeat().touch(job.key());
        return ClaimedJob.of(job.key(), next, rev.getAsLong());
    }

    public IResponse<Void> confirmManual(JobAttemptStub stub) {
        var job = require(stub);
        var prev = job.value();
        if (!prev.isAwaitingManualConfirm()) {
            return LifecycleErrors.LIFECYCLE_JOB_DISALLOWED_BY_STATE
                    .response("Operation not allowed in the job's current state: {0}", prev.status());
        }
        var current = actor.unwrap();
        var next = prev.toScheduled()
                .withManualConfirmedAt(Instant.now())
                .withManualConfirmedBy(current != null ? current.identifier() : null);
        var rev = store.cas(job, next);
        if (rev.isEmpty()) {
            log.debug("[Workflow] Manual confirm CAS conflict attempt={}", stub);
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(stub);
        }
        log.info("[Workflow] Manual job confirmed attempt={}", stub);
        return ok();
    }

    public IResponse<Void> promoteDelayed(JobAttemptStub stub) {
        var job = require(stub);
        if (job.status() != JobAttemptStatus.DELAYED) {
            log.warn("[Workflow] Job promote skipped: status not DELAYED attempt={} status={}",
                    stub, job.status());
            return LifecycleErrors.LIFECYCLE_JOB_STATE_CONFLICT.response(
                    "Job state conflict: current status is {0}", job.status()
            );
        }
        var next = job.value().toScheduled();
        var rev = store.cas(job, next);
        if (rev.isEmpty()) {
            log.debug("[Workflow] Job promote CAS conflict attempt={}", stub);
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(stub);
        }
        log.info("[Workflow] Job promoted to SCHEDULED attempt={}", stub);
        return ok();
    }

    private JobState.Result resolveResult(Long jobId, JobReport report) {
        var options = planRepo.requireOptionsByJobId(jobId);

        var builder = JobState.Result.builder()
                .checksum(report.traceChecksum())
                .sizeBytes(report.traceSizeBytes())
                .exitCode(report.exitCode())
                .failureReason(report.failureReason());

        var failureAllowed = switch (report.status()) {
            case CREATED,
                 MANUAL,
                 PREPARING,
                 SCHEDULED,
                 RUNNING,
                 CANCELING,
                 PENDING,
                 DELAYED -> throw new IllegalStateException("Job is not terminal, status=" + report.status());
            case SUCCESS,
                 SKIPPED,
                 CANCELED -> false;
            case FAILED -> JobPolicy.isAllowableFailure(options, report.exitCode());
        };
        builder.failureAllowed(failureAllowed);

        var shouldRetry = JobPolicy.shouldRetry(report, options, failureAllowed);
        builder.shouldRetry(shouldRetry);
        return builder.build();
    }

    public IResponse<Void> complete(JobReport report) {
        var attempt = report.stub();
        var job = require(attempt);
        var prev = job.value();
        if (prev.status().isTerminal()) {
            log.debug("[Workflow] Job already completed attempt={} status={}", attempt, prev.status());
            return ok();
        }

        var result = resolveResult(prev.jobId(), report);
        var next = prev.toBuilder()
                .status(report.status())
                .completedAt(report.completedAt())
                .result(result)
                .build();

        var sides = next.shouldRetry()
                ? new SidePut[0]
                : buildRelationSidePuts(job.key(), next, next.dependents());

        var rev = store.cas(job, next, sides);
        if (rev.isEmpty()) {
            log.debug("[Workflow] Job complete CAS conflict attempt={}", attempt);
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(attempt);
        }

        log.info(
                "[Workflow] Job completed attempt={} status={} exit={} reason={} traceSize={}",
                attempt, next.status(), report.exitCode(), report.failureReason(), report.traceSizeBytes()
        );
        if (!next.shouldRetry()) {
            store.heartbeat().tryStop(job.key());
        }
        return ok();
    }

    public IResponse<Void> cancel(JobAttemptStub attempt, String reason) {
        var job = require(attempt);
        var prev = job.value();
        if (!prev.isCancelable()) {
            return LifecycleErrors.LIFECYCLE_JOB_DISALLOWED_BY_STATE.response(
                    "Operation not allowed in the job's current state: {0}", prev.status()
            );
        }
        var current = actor.unwrap();
        var next = prev.toCancelRequested(reason)
                .withCanceledBy(current != null ? current.identifier() : null);
        var rev = store.cas(job, next);
        if (rev.isEmpty()) {
            log.debug("[Workflow] Job cancel CAS conflict attempt={}", attempt);
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(attempt);
        }
        if (next.isTerminal()) {
            store.heartbeat().tryStop(attempt.job());
        }
        metrics.jobs().canceledManual(1);
        log.info("[Workflow] Job canceled attempt={}", attempt);
        return ok();
    }

    IResponse<Void> cancelByStage(StageStub stage, String reason) {
        var jobs = store.listIn(stage);
        var transitions = new ArrayList<JobStateRecord>();
        for (var job : jobs) {
            var prev = job.value();
            if (!prev.isCancelable()) {
                continue;
            }
            transitions.add(job.withValue(prev.toCancelRequested(reason)));
        }
        if (transitions.isEmpty()) {
            return IResponse.ok();
        }
        var rev = store.casBatch(transitions);
        if (rev.isEmpty()) {
            log.debug("[Workflow] Cancel jobs CAS conflict stage={}", stage);
            return LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED.casFailed(stage);
        }
        log.info("[Workflow] Jobs canceled stage={} count={}", stage, transitions.size());
        metrics.jobs().canceledCascade(transitions.size());
        for (var tran : transitions) {
            if (tran.isTerminal()) {
                store.heartbeat().tryStop(tran.key());
            }
        }
        return IResponse.ok();
    }

    private boolean isDependenciesSatisfied(JobStateRecord job) {
        var relations = job.value().dependencies();
        if (relations.isEmpty()) {
            return true;
        }
        var mapped = Maps.mapping(
                relationStore.listIn(job.key()),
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

    @lombok.Getter
    @Accessors(fluent = true)
    @lombok.RequiredArgsConstructor
    static class DispatchContext {
        private final StageFate fate;
        private final List<Dispatch> transitions = new ArrayList<>();
        private final List<SidePut<?, ?>> sides = new ArrayList<>();

        void add(Dispatch transition) {
            transitions.add(transition);
        }

        void add(SidePut<?, ?> side) {
            sides.add(side);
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
