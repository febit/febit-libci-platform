/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.JobAttemptTrait;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.record.JobAttemptRecord;
import org.febit.libci.platform.jmodel.table.TJobAttempt;
import org.febit.libci.platform.workflow.contract.state.JobState;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public class JobAttemptDao extends BaseReadWriteDao<TJobAttempt, JobAttemptPO, UUID, JobAttemptRecord> {

    private static final List<JobAttemptStatus> SKIPPABLE = Arrays.stream(JobAttemptStatus.values())
            .filter(JobAttemptStatus::isSkippable)
            .toList();

    public JobAttemptDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    public JobAttemptTrait findTraitByIid(Long jobId, Integer attempt) {
        return dsl().select(
                        T.ID,
                        T.JOB_ID,
                        T.JOB_IID,
                        T.STAGE_IID,
                        T.PIPELINE_ID,
                        T.ATTEMPT
                )
                .from(T)
                .where(
                        T.JOB_ID.eq(jobId),
                        T.ATTEMPT.eq(attempt)
                )
                .fetchOneInto(JobAttemptTraitImpl.class);
    }

    public List<JobAttemptPO> list(PipelineStub pipe) {
        return listBy(
                T.PIPELINE_ID.eq(pipe.pipelineId())
        );
    }

    public List<JobAttemptPO> listRunningByRunner(long runnerId) {
        return listBy(
                T.RUNNER_ID.eq(runnerId),
                T.STATUS.eq(JobAttemptStatus.RUNNING)
        );
    }

    public List<JobAttemptPO> findByPipelineAndRevisions(PipelineStub pipe, Collection<Long> revisions) {
        if (revisions.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.PIPELINE_ID.eq(pipe.pipelineId()),
                T.STATUS_REVISION.in(revisions)
        );
    }

    @Nullable
    public JobAttemptPO findByAttempt(long pipelineId, int jobIid, int attempt) {
        return dsl().selectFrom(T)
                .where(
                        T.PIPELINE_ID.eq(pipelineId),
                        T.JOB_IID.eq(jobIid),
                        T.ATTEMPT.eq(attempt)
                )
                .fetchOne(mapper());
    }

    public List<JobAttemptPO> listLatestByJobIds(List<Long> jobIds) {
        if (jobIds.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.JOB_ID.in(jobIds),
                T.LATEST.isTrue()
        );
    }

    /**
     * An attempt row may already exist when a prior dispatch inserted it but lost the etcd CAS;
     * a replay then reuses the same attempt number. Conflict on (job_id, attempt) is benign.
     */
    public void insertIgnoreForRetry(List<JobAttemptPO> pos) {
        if (pos.isEmpty()) {
            return;
        }
        dsl().batch(pos.stream()
                        .map(po -> dsl().insertInto(T)
                                .set(po.toRecord())
                                .onConflict(T.JOB_ID, T.ATTEMPT)
                                .doNothing())
                        .toList())
                .execute();
    }

    public int cancelUnfinished(PipelineStub pipe, Instant completedAt) {
        return terminateUnfinished(pipe, JobAttemptStatus.CANCELED, completedAt);
    }

    public int failUnfinished(PipelineStub pipe, Instant completedAt) {
        return terminateUnfinished(pipe, JobAttemptStatus.FAILED, completedAt);
    }

    private int terminateUnfinished(PipelineStub pipe, JobAttemptStatus status, Instant completedAt) {
        return dsl().update(T)
                .set(T.STATUS, status)
                .set(T.STATUS_REVISION, PipelineDao.ORPHAN_TERMINAL_REVISION)
                .set(T.COMPLETED_AT, completedAt)
                .set(T.UPDATED_AT, Instant.now())
                .where(T.PIPELINE_ID.eq(pipe.pipelineId()))
                .and(T.LATEST.isTrue())
                .and(T.STATUS.in(JobAttemptStatus.RUNNING, JobAttemptStatus.CANCELING))
                .execute();
    }

    public int skipNotStarted(PipelineStub pipe, Instant completedAt) {
        return dsl().update(T)
                .set(T.STATUS, JobAttemptStatus.SKIPPED)
                .set(T.STATUS_REVISION, PipelineDao.ORPHAN_TERMINAL_REVISION)
                .set(T.COMPLETED_AT, completedAt)
                .set(T.UPDATED_AT, Instant.now())
                .where(T.PIPELINE_ID.eq(pipe.pipelineId()))
                .and(T.LATEST.isTrue())
                .and(T.STATUS.in(SKIPPABLE))
                .execute();
    }

    public boolean patch(JobState state, long revision) {
        var now = Instant.now();
        var dsl = dsl().update(T)
                .set(T.STATUS, state.status())
                .set(T.UPDATED_AT, now)
                .set(T.STATUS_REVISION, revision)
                .set(T.SCHEDULED_AT, state.scheduledAt())
                .set(T.STARTED_AT, state.startedAt())
                .set(T.MANUAL_CONFIRMED_AT, state.manualConfirmedAt())
                .set(T.COMPLETED_AT, state.completedAt());

        var result = state.result();
        dsl = dsl.set(T.FAILURE_REASON, result == null ? null : result.failureReason())
                .set(T.FAILURE_ALLOWED, result != null && result.failureAllowed())
                .set(T.EXIT_CODE, result == null ? null : result.exitCode())
                .set(T.TRACE_CHECKSUM, result == null ? null : result.checksum())
                .set(T.TRACE_SIZE_BYTES, result == null ? null : result.sizeBytes());
        if (state.runnerId() != null) {
            dsl = dsl.set(T.RUNNER_ID, state.runnerId());
        }
        if (state.manualConfirmedBy() != null) {
            dsl = dsl.set(T.MANUAL_CONFIRMED_BY, state.manualConfirmedBy());
        }
        if (state.canceledBy() != null) {
            dsl = dsl.set(T.CANCELED_BY, state.canceledBy());
        }
        var changed = dsl.where(
                        T.JOB_ID.eq(state.jobId()),
                        T.ATTEMPT.eq(state.attempt()),
                        DSL.or(
                                T.STATUS_REVISION.eq(0L),
                                T.STATUS_REVISION.lessThan(revision)
                        )
                )
                .execute();
        return changed == 1;
    }
}
