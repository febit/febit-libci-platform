/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.service;

import org.febit.lang.protocol.IResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.StagePO;
import org.febit.libci.platform.workflow.component.etcd.RuntimeStateUnreadableException;
import org.febit.libci.platform.workflow.config.LifecycleOrphanProps;
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.repository.StageRepo;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.PipelineStore;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.febit.lang.util.Defaults.nvl;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class OrphanTerminationService {

    private static final String FAILURE_RUNTIME_STATE_LOST = "runtime_state_lost";

    private final PipelineStore pipelineStore;
    private final JobStore jobStore;

    private final PipelineRepo pipelineRepo;
    private final StageRepo stageRepo;
    private final JobAttemptRepo jobAttemptRepo;

    private final PipelineTerminalActivity terminalActivity;

    private final LifecycleOrphanProps orphanProps;

    private final PlatformTransactionManager txManager;

    public boolean fail(PipelineStub stub) {
        var po = pipelineRepo.find(stub);
        if (po == null || po.getStatus().isTerminal()) {
            return false;
        }
        try {
            if (pipelineStore.find(stub) != null) {
                return false;
            }
        } catch (RuntimeStateUnreadableException e) {
            // Rethrowing would hot-loop the shared guard queue while etcd is down; the sweep is best-effort
            // and a later CDC event re-offers it.
            log.warn("[Workflow] Orphan fail skipped: runtime state unreadable pipeline={}", stub, e);
            return false;
        }

        var completedAt = Instant.now();
        var failed = new TransactionTemplate(txManager).execute(status -> {
            if (pipelineRepo.failOrphan(stub, FAILURE_RUNTIME_STATE_LOST, completedAt) == 0) {
                return false;
            }
            stageRepo.failOrphan(stub, completedAt);
            jobAttemptRepo.failOrphan(stub, completedAt);
            Auths.scope(Auths.SYSTEM, () ->
                    terminalActivity.publish(pipelineRepo.require(stub), PipelineStatus.FAILED, completedAt)
            );
            return true;
        });
        if (!Boolean.TRUE.equals(failed)) {
            return false;
        }
        log.warn("[Workflow] Orphan pipeline marked failed pipeline={} completedAt={}", stub, completedAt);
        return true;
    }

    public IResponse<Void> cancel(PipelineStub stub) {
        var po = pipelineRepo.find(stub);
        if (po == null) {
            return LifecycleErrors.LIFECYCLE_PIPELINE_NOT_FOUND.response("Pipeline DB record not found: {0}", stub);
        }
        if (po.getStatus().isTerminal()) {
            log.info("[Workflow] Orphan cancel skipped: already terminal pipeline={} status={}",
                    stub, po.getStatus());
            return IResponse.ok();
        }

        try {
            if (pipelineStore.find(stub) != null) {
                log.info("[Workflow] Orphan cancel refused: runtime state present pipeline={}", stub);
                return LifecycleErrors.LIFECYCLE_PIPELINE_DISALLOWED_BY_RUNTIME_STATE.response(
                        "Pipeline is still alive, use normal cancel: {0}", stub);
            }
        } catch (RuntimeStateUnreadableException e) {
            return unreadable(stub, e);
        }

        var jobs = jobAttemptRepo.list(stub);
        try {
            if (hasLiveHeartbeat(unfinished(jobs))) {
                log.info("[Workflow] Orphan cancel refused: job heartbeat alive pipeline={}", stub);
                return LifecycleErrors.LIFECYCLE_PIPELINE_DISALLOWED_BY_RUNTIME_STATE.response(
                        "Pipeline is still alive, use normal cancel: {0}", stub);
            }
        } catch (RuntimeStateUnreadableException e) {
            return unreadable(stub, e);
        }

        var lastUpdatedAt = lastUpdatedAt(po, stageRepo.listByPipeline(stub), jobs);
        var grace = orphanProps.grace();
        // Still inside the grace window: the pipeline may yet finish or be cancelled normally.
        boolean withinGracePeriod = lastUpdatedAt != null
                && Duration.between(lastUpdatedAt, Instant.now()).compareTo(grace) < 0;
        if (withinGracePeriod) {
            log.info("[Workflow] Orphan cancel refused: grace not elapsed pipeline={} lastUpdatedAt={}",
                    stub, lastUpdatedAt);
            return LifecycleErrors.LIFECYCLE_PIPELINE_DISALLOWED_BY_GRACE_PERIOD.response(
                    "Orphan cancel not allowed within grace period {0}: {1}", grace, stub);
        }

        var completedAt = nvl(lastUpdatedAt, Instant::now);
        var terminated = new TransactionTemplate(txManager).execute(status -> {
            // Only the request that actually moves the pipeline may cascade and publish, so concurrent
            // callers cannot emit a second activity for the same termination.
            if (pipelineRepo.cancelOrphan(stub, completedAt) == 0) {
                return false;
            }
            // No Auths.scope here: the caller's subject is already in place.
            stageRepo.cancelOrphan(stub, completedAt);
            jobAttemptRepo.cancelOrphan(stub, completedAt);
            terminalActivity.publish(po, PipelineStatus.CANCELED, completedAt);
            return true;
        });
        if (!Boolean.TRUE.equals(terminated)) {
            log.info("[Workflow] Orphan cancel skipped: converged concurrently pipeline={}", stub);
            return IResponse.ok();
        }
        log.warn("[Workflow] Orphan pipeline canceled pipeline={} completedAt={}", stub, completedAt);
        return IResponse.ok();
    }


    private static IResponse<Void> unreadable(PipelineStub stub, RuntimeStateUnreadableException e) {
        log.warn("[Workflow] Orphan cancel refused: runtime state unreadable pipeline={}", stub, e);
        return LifecycleErrors.LIFECYCLE_PIPELINE_RUNTIME_UNREADABLE.response(
                "Pipeline runtime state is unreadable, retry later: {0}", stub);
    }

    private static List<JobAttemptPO> unfinished(List<JobAttemptPO> jobs) {
        return jobs.stream()
                .filter(job -> Boolean.TRUE.equals(job.getLatest()))
                .filter(job -> job.getStatus() != null && !job.getStatus().isTerminal())
                .toList();
    }

    private boolean hasLiveHeartbeat(List<JobAttemptPO> unfinished) {
        for (var job : unfinished) {
            if (jobStore.heartbeat().isAlive(JobStub.of(job))) {
                return true;
            }
        }
        return false;
    }

    private static @Nullable Instant lastUpdatedAt(
            PipelinePO po,
            List<StagePO> stages,
            List<JobAttemptPO> jobs
    ) {
        var latest = po.getUpdatedAt();
        for (var stage : stages) {
            latest = later(latest, stage.getUpdatedAt());
        }
        for (var job : jobs) {
            latest = later(latest, job.getUpdatedAt());
        }
        return latest;
    }

    private static @Nullable Instant later(@Nullable Instant current, @Nullable Instant candidate) {
        if (candidate == null) {
            return current;
        }
        if (current == null) {
            return candidate;
        }
        return candidate.isAfter(current) ? candidate : current;
    }
}
