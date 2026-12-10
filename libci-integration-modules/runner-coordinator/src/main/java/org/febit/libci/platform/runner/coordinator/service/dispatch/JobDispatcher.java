/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service.dispatch;

import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.util.NanosDeadline;
import org.febit.libci.platform.runner.coordinator.config.JobFetchProps;
import org.febit.libci.platform.runner.coordinator.model.fetch.CandidateQuery;
import org.febit.libci.platform.runner.coordinator.model.fetch.RunnerFetchCriteria;
import org.febit.libci.platform.runner.coordinator.model.fetch.ScheduledJobRow;
import org.febit.libci.platform.runner.coordinator.repository.GitRepoRepo;
import org.febit.libci.platform.workflow.client.WfJobApi;
import org.febit.libci.platform.workflow.client.WfRunnerApi;
import org.febit.libci.platform.workflow.contract.model.ClaimedJob;
import org.febit.libci.platform.workflow.contract.model.JobClaimResult;
import org.febit.libci.platform.workflow.contract.model.JobStateVO;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class JobDispatcher {

    private final NotifyHub hub;
    private final WfJobApi jobApi;

    private final WfRunnerApi runnerApi;
    private final GitRepoRepo gitRepoRepo;
    private final ScheduledJobQueue queue;

    private final JobFetchProps props;

    private static long queuedSecondsOrMinusOne(@Nullable Instant scheduledAt) {
        if (scheduledAt == null) {
            return -1;
        }
        return Math.max(0, Duration.between(scheduledAt, Instant.now()).getSeconds());
    }

    @Nullable
    public JobStateVO fetch(RunnerFetchCriteria runner) {
        if (!runner.enabled()) {
            log.debug("[Dispatch] Runner disabled, skip fetch runner={}", runner.id());
            return null;
        }
        var deadline = NanosDeadline.of(props.timeout());
        var query = runner.toQuery(props.candidateFetchLimit());
        log.debug(
                "[Dispatch] Start fetch runner={} scope={} runUntagged={} tags={} timeout={}ms",
                runner.id(), runner.scope(), runner.runUntagged(), runner.tags(), props.timeout().toMillis()
        );
        // Must register before querying: a signal fired in between would otherwise be lost.
        var handle = hub.register(runner.routingKeys(), _ -> true);
        try {
            while (true) {
                if (!hub.isAccepting()) {
                    log.debug("[Dispatch] Hub shutting down, abort fetch runner={}", runner.id());
                    return null;
                }
                var remaining = deadline.remaining();
                if (!remaining.isPositive()) {
                    log.debug("[Dispatch] Fetch timeout runner={} remaining={}ms", runner.id(), remaining.toMillis());
                    return null;
                }
                runnerApi.heartbeat(runner.id());
                var claimed = tryClaim(runner, query);
                if (claimed != null) {
                    return claimed;
                }
                var waitFor = remaining.compareTo(props.pollTimeout()) > 0 ? props.pollTimeout() : remaining;
                log.debug(
                        "[Dispatch] No candidate, await runner={} waitFor={}ms remaining={}ms",
                        runner.id(), waitFor.toMillis(), remaining.toMillis()
                );
                hub.await(handle, waitFor);
            }
        } finally {
            hub.unregister(handle);
            log.debug("[Dispatch] Unregistered runner={}", runner.id());
        }
    }

    @Nullable
    private JobStateVO tryClaim(RunnerFetchCriteria runner, CandidateQuery query) {
        var rows = queue.queryCandidate(query);

        var claimTried = false;
        var skipped = 0;
        ScheduledJobRow firstSkipped = null;
        String firstReason = null;
        for (var row : rows) {
            var reason = ineligibleReason(runner, row);
            if (reason != null) {
                if (firstSkipped == null) {
                    firstSkipped = row;
                    firstReason = reason;
                }
                skipped++;
                continue;
            }
            var claimed = claimCandidate(runner, row, !claimTried);
            claimTried = true;
            if (claimed != null) {
                return claimed;
            }
        }
        if (firstSkipped != null) {
            log.debug(
                    "[Dispatch] Candidates skipped runner={} skipped={}/{} firstJobId={} firstReason={}",
                    runner.id(), skipped, rows.size(), firstSkipped.jobId(), firstReason
            );
        }
        return null;
    }

    @Nullable
    private JobStateVO claimCandidate(RunnerFetchCriteria runner, ScheduledJobRow row, boolean head) {
        var attempt = new JobAttemptStub(row.pipelineId(), row.stageIid(), row.jobIid(), row.attempt());
        var response = jobApi.claim(row.jobId(), row.attempt(), runner.id());
        if (response.isFailed() || response.getData() == null) {
            throw new IllegalStateException(
                    "Failed to claim job: jobId=" + row.jobId()
                            + " attempt=" + row.attempt()
                            + " runnerId=" + runner.id()
                            + ", response=" + response.getMessage()
            );
        }
        var result = response.getData().toResult();
        return switch (result) {
            case ClaimedJob claimed -> {
                queue.remove(row.id().jobId(), row.id().attempt(), row.stateRevision());
                log.debug(
                        "[Dispatch] CLAIMED & dequeued runner={} jobId={} attempt={} queued={}s",
                        runner.id(), row.jobId(), row.attempt(),
                        queuedSecondsOrMinusOne(row.scheduledAt())
                );
                yield claimed.state();
            }
            case JobClaimResult.Rejected.NOT_FOUND -> {
                queue.remove(row.id().jobId(), row.id().attempt(), row.stateRevision());
                log.debug(
                        "[Dispatch] Candidate gone (NOT_FOUND) -> dequeue jobId={} attempt={}",
                        row.jobId(), row.attempt()
                );
                yield null;
            }
            case JobClaimResult.Rejected.NOT_SCHEDULED -> {
                log.debug(
                        "[Dispatch] Candidate no longer SCHEDULED, skip (watch will dequeue) jobId={} attempt={}",
                        row.jobId(), row.attempt()
                );
                yield null;
            }
            case JobClaimResult.Rejected.CAS_CONFLICT -> {
                if (head) {
                    cooldownIfStillScheduled(attempt, row);
                }
                log.debug(
                        "[Dispatch] Candidate CAS conflict (lost to peer), skip jobId={} attempt={}",
                        row.jobId(), row.attempt()
                );
                yield null;
            }
        };
    }

    private void cooldownIfStillScheduled(JobAttemptStub attempt, ScheduledJobRow row) {
        JobStateVO state;
        try {
            var rechecked = jobApi.state(row.jobId(), row.attempt());
            if (rechecked.isFailed()) {
                log.warn(
                        "[Dispatch] Cooldown re-check failed (API response) jobId={} attempt={} response={}",
                        row.jobId(), row.attempt(), rechecked
                );
            }
            state = rechecked.isFailed() ? null : rechecked.getData();
        } catch (RuntimeException e) {
            // Must never fail the fetch: retry happens on the next window.
            log.warn("[Dispatch] Cooldown re-check failed jobId={} attempt={}", row.jobId(), row.attempt(), e);
            return;
        }
        if (state == null || !state.isScheduled()) {
            return;
        }
        var failCount = row.failCount() + 1;
        var until = Instant.now()
                .plus(props.backoffOf(failCount))
                .truncatedTo(ChronoUnit.MILLIS);
        queue.setCooldown(row.jobId(), row.attempt(), until, failCount);
        hub.signalAt(row.toSignal(), until);
        log.debug(
                "[Dispatch] Head candidate backed off (cooldown) jobId={} attempt={} failCount={} until={}",
                row.jobId(), row.attempt(), failCount, until
        );
    }

    private @Nullable String ineligibleReason(RunnerFetchCriteria runner, ScheduledJobRow row) {
        if (row.tagCount() > 0) {
            var tags = runner.tags();
            if (tags.isEmpty()) {
                return "runner has no tags but job requires " + row.tags();
            }
            if (!CollectionUtils.containsAll(tags, row.tags())) {
                return "runner tags " + tags + " missing required " + row.tags();
            }
        } else if (!runner.runUntagged()) {
            return "job untagged but runner.runUntagged=false";
        }
        if (runner.locked()
                && !Objects.equals(runner.projectId(), row.projectId())) {
            return "runner locked to project " + runner.projectId() + " but job project " + row.projectId();
        }
        // GitRepoRepo.find excludes soft-deleted rows: null means the repo has been unlinked.
        // Archived repos are still returned by find() and remain dispatchable, and jobs already
        // CLAIMED/RUNNING are untouched — this check only screens not-yet-claimed candidates.
        var repoId = row.gitRepoId();
        if (repoId != null && gitRepoRepo.find(repoId) == null) {
            return "git repo " + repoId + " is unlinked";
        }
        return null;
    }
}
