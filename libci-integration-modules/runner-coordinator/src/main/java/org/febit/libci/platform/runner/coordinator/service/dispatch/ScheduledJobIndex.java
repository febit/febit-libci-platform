/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service.dispatch;

import org.febit.lang.util.Sets;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.runner.coordinator.config.JobFetchProps;
import org.febit.libci.platform.runner.coordinator.model.fetch.JobSignal;
import org.febit.libci.platform.runner.coordinator.model.fetch.ScheduledJobRow;
import org.febit.libci.platform.runner.coordinator.repository.JobPlanRepo;
import org.febit.libci.platform.runner.coordinator.util.JobTimeouts;
import org.febit.libci.platform.workflow.client.WfJobApi;
import org.febit.libci.platform.workflow.contract.cdc.event.CdcEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateRemovedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.RunnerHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.StageStateChangedEvent;
import org.febit.libci.platform.workflow.contract.model.JobStateVO;
import org.febit.libci.platform.workflow.contract.model.ScheduledJobPage;
import org.febit.libci.platform.workflow.contract.model.ScheduledReconcileView;
import org.febit.libci.platform.workflow.contract.state.JobState;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;

import static org.febit.lang.util.Defaults.nvl;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class ScheduledJobIndex {

    private static final int REPLAY_PAGE_SIZE = 512;

    private final WfJobApi jobApi;
    private final JobPlanRepo jobPlanRepo;
    private final ScheduledJobQueue queue;
    private final NotifyHub notifyHub;
    private final JobFetchProps props;
    private final TaskScheduler taskScheduler;

    private volatile boolean started = false;
    private volatile ScheduledFuture<?> reconciling;

    @PostConstruct
    public void activateIndex() {
        started = true;
        var interval = props.reconcileInterval();
        reconciling = taskScheduler.scheduleWithFixedDelay(this::reconcile, interval);
        log.info("[JobIndex] index reconcile activated, interval={}", interval);
    }

    /**
     * Must stay after the listener containers start: {@code @RabbitListener} starts in the SmartLifecycle phase.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        reconcile();
        replayScheduledJobs();
    }

    @PreDestroy
    public void stop() {
        started = false;
        var scheduled = reconciling;
        if (scheduled != null) {
            scheduled.cancel(false);
            reconciling = null;
        }
        log.info("[JobIndex] CDC consumer stopped");
    }

    void onEvent(CdcEvent event) {
        switch (event) {
            case JobStateChangedEvent e -> onStateChanged(e);
            case JobStateRemovedEvent e -> onRemoved(e);
            case PipelineStateChangedEvent _, StageStateChangedEvent _,
                 JobHeartbeatLostEvent _, RunnerHeartbeatLostEvent _ -> {
            }
        }
    }

    private void onStateChanged(JobStateChangedEvent event) {
        if (!started) {
            return;
        }
        try {
            var next = event.state();
            if (next.status() == JobAttemptStatus.SCHEDULED) {
                log.debug(
                        "[JobIndex] SCHEDULED event jobId={} attempt={} rev={} -> enqueue",
                        next.jobId(), next.attempt(), event.revision()
                );
                upsert(JobStateVO.of(event.job(), next, event.revision()));
                return;
            }
            dequeue(event.prev(), event.revision(), "state-leave");
        } catch (Exception e) {
            log.error("[JobIndex] CDC event failed key={}", event.job(), e);
        }
    }

    private void onRemoved(JobStateRemovedEvent event) {
        if (!started) {
            return;
        }
        dequeue(event.state(), event.revision(), "removed");
    }

    private void dequeue(@Nullable JobState prev, long revision, String cause) {
        if (prev == null || !prev.isScheduled()) {
            return;
        }
        log.debug(
                "[JobIndex] {} jobId={} attempt={} rev={} -> dequeue",
                cause, prev.jobId(), prev.attempt(), revision
        );
        queue.remove(prev.jobId(), prev.attempt(), revision);
    }

    public void reconcile() {
        if (!started) {
            return;
        }
        try {
            log.debug("[JobIndex] Reconcile started");
            var view = scanScheduled();
            var live = identifiedOnly(view.scheduled());
            doReconcile(view.revision(), Sets.collect(live, ScheduledJobRow.Id::of));
            backfillMissing(live);
        } catch (Throwable e) {
            log.error("[JobIndex] Reconcile failed", e);
        }
    }

    /**
     * A row without a job id cannot address the queue; skipping it must not abort the round, or one bad row
     * would disable both the stale-row cleanup and the backfill, which are this replica's only self-healing path.
     */
    private List<JobStateVO> identifiedOnly(List<JobStateVO> scheduled) {
        var live = new ArrayList<JobStateVO>(scheduled.size());
        for (var state : scheduled) {
            if (state.getJobId() == null) {
                log.warn(
                        "[JobIndex] Scheduled job without jobId skipped pipeline={} stage={} iid={} attempt={}",
                        state.getPipelineId(), state.getStageIid(), state.getIid(), state.getAttempt()
                );
                continue;
            }
            live.add(state);
        }
        return live;
    }

    void doReconcile(long revision, Set<ScheduledJobRow.Id> live) {
        var removed = queue.reconcileRemoveStale(live, revision);
        if (removed > 0) {
            log.info("[JobIndex] Reconciled removed={} at rev={}", removed, revision);
        }
    }

    /**
     * Mandatory: reconcile drops dead rows only, a missed SCHEDULED event would leave the job unschedulable forever.
     */
    private void backfillMissing(List<JobStateVO> live) {
        for (var state : live) {
            if (queue.contains(state.getJobId(), state.getAttempt())) {
                continue;
            }
            log.info(
                    "[JobIndex] Reconcile backfill jobId={} attempt={} rev={}",
                    state.getJobId(), state.getAttempt(), state.getRevision()
            );
            upsert(state);
        }
    }

    private ScheduledReconcileView scanScheduled() {
        var scheduled = new ArrayList<JobStateVO>();
        long revision = 0L;
        String after = null;
        do {
            var page = requirePage(after);
            if (revision == 0L) {
                revision = page.revision();
            }
            scheduled.addAll(page.rows());
            after = advanceCursor(after, page.nextAfter());
        } while (after != null);
        return new ScheduledReconcileView(revision, scheduled);
    }

    private ScheduledJobPage requirePage(@Nullable String after) {
        var response = jobApi.scheduled(after, REPLAY_PAGE_SIZE);
        if (response == null || response.isFailed() || response.getData() == null) {
            throw new IllegalStateException(
                    "Failed to scan scheduled jobs: status=%s code=%s message=%s hasData=%s"
                            .formatted(
                                    response == null ? null : response.getStatus(),
                                    response == null ? null : response.getCode(),
                                    response == null ? null : response.getMessage(),
                                    response != null && response.getData() != null
                            )
            );
        }
        return response.getData();
    }

    private static String advanceCursor(@Nullable String previous, @Nullable String next) {
        if (next != null && Objects.equals(next, previous)) {
            throw new IllegalStateException("Scheduled job cursor did not advance: " + next);
        }
        return next;
    }

    private void replayScheduledJobs() {
        int scheduledCount = 0;
        try {
            String after = null;
            do {
                var page = requirePage(after);
                page.rows().forEach(this::upsert);
                scheduledCount += page.rows().size();
                after = advanceCursor(after, page.nextAfter());
            } while (after != null);
            log.info("[JobIndex] Replay complete jobs={}", scheduledCount);
        } catch (Exception e) {
            log.error("[JobIndex] Replay failed after jobs={}", scheduledCount, e);
        }
    }

    private void upsert(JobStateVO state) {
        var stub = JobStub.of(state.getPipelineId(), state.getStageIid(), state.getIid());
        var scheduledAt = state.getScheduledAt();
        if (scheduledAt == null) {
            log.warn(
                    "[JobIndex] Scheduled job without scheduledAt, skip jobId={} attempt={}",
                    state.getJobId(), state.getAttempt()
            );
            return;
        }
        try {
            var plan = jobPlanRepo.requireByJobId(state.getJobId());
            var spec = jobPlanRepo.requireSpecBy(stub);
            var attrs = plan.getAttrs();
            var protectedRef = isRefProtected(attrs);
            var sharedEnabled = isSharingEnabled(attrs);
            var tags = spec.tags();

            var rec = ScheduledJobRow.builder()
                    .jobId(state.getJobId())
                    .attempt(state.getAttempt())
                    .pipelineId(state.getPipelineId())
                    .stageIid(state.getStageIid())
                    .jobIid(state.getIid())
                    .projectId(plan.getProjectId())
                    .gitRepoId(plan.getGitRepoId())
                    .tags(tags)
                    .tagCount(tags.size())
                    .protectedRef(protectedRef)
                    .sharedEnabled(sharedEnabled)
                    .timeoutSec(JobTimeouts.resolveTimeoutSeconds(spec))
                    .scheduledAt(scheduledAt)
                    .stateRevision(nvl(state.getRevision(), 0L))
                    .failCount(0)
                    .build();

            if (queue.upsert(rec) > 0) {
                log.debug(
                        "[JobIndex] Enqueued, signaling waiters projectId={} gitRepoId={} sharedEnabled={} jobId={} attempt={}",
                        plan.getProjectId(), plan.getGitRepoId(), sharedEnabled, state.getJobId(), state.getAttempt()
                );
                notifyHub.signal(new JobSignal(plan.getProjectId(), plan.getGitRepoId(), sharedEnabled));
            }
        } catch (Exception e) {
            log.error("[JobIndex] Index failed job={} attempt={}", state.getJobId(), state.getAttempt(), e);
        }
    }

    // A ref is protected only when explicitly flagged; an unset attr is treated as not protected.
    private static boolean isRefProtected(@Nullable JobAttrs attrs) {
        return attrs != null && Boolean.TRUE.equals(attrs.getRefProtected());
    }

    // Sharing is allowed unless explicitly disabled; an unset attr defaults to enabled.
    private static boolean isSharingEnabled(@Nullable JobAttrs attrs) {
        return attrs == null || !Boolean.FALSE.equals(attrs.getSharedEnabled());
    }
}
