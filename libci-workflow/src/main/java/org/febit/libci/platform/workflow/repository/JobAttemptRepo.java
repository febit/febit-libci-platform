/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.febit.boot.util.Errors;
import org.febit.lang.Tuple2;
import org.febit.lang.util.Lists;
import org.febit.lang.util.Maps;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.JobAttemptTrait;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.util.Millis;
import org.febit.libci.platform.common.util.Uuid7;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.repository.dao.JobAttemptDao;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Repository
@lombok.RequiredArgsConstructor
public class JobAttemptRepo {

    private final JobAttemptDao dao;

    public List<JobAttemptPO> list(PipelineStub pipe) {
        return dao.list(pipe);
    }

    public List<JobAttemptPO> listRunningByRunner(long runnerId) {
        return dao.listRunningByRunner(runnerId);
    }

    public JobAttemptTrait requireTraitByAttempt(Long jobId, Integer attempt) {
        var trait = dao.findTraitByIid(jobId, attempt);
        Errors.NOT_FOUND.whenNull(trait, "Job-attempt not found: {0}#{1}", jobId, attempt);
        assert trait != null;
        return trait;
    }

    public List<JobAttemptPO> findByPipelineAndRevisions(PipelineStub pipe, Collection<Long> revisions) {
        if (revisions.isEmpty()) {
            return List.of();
        }
        return dao.findByPipelineAndRevisions(pipe, revisions);
    }

    @Nullable
    public JobAttemptPO findByAttempt(JobAttemptStub stub) {
        return dao.findByAttempt(stub.pipelineId(), stub.jobIid(), stub.attempt());
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean patch(JobState state, long revision) {
        return dao.patch(state, revision);
    }

    public void cancelOrphan(PipelineStub pipe, Instant completedAt) {
        dao.cancelUnfinished(pipe, completedAt);
        dao.skipNotStarted(pipe, completedAt);
    }

    public void failOrphan(PipelineStub pipe, Instant completedAt) {
        dao.failUnfinished(pipe, completedAt);
        dao.skipNotStarted(pipe, completedAt);
    }

    @Transactional(rollbackFor = Exception.class)
    public List<JobAttemptPO> createAttempts(PipelinePO pipe, List<Tuple2<JobPlanPO, JobPO>> tuples) {
        var pos = Lists.collect(tuples, tuple -> construct(pipe, tuple.v1(), tuple.v2()));
        dao.insert(pos);
        return pos;
    }

    private JobAttemptPO construct(PipelinePO pipe, JobPlanPO plan, JobPO job) {
        var po = new JobAttemptPO();

        var now = Millis.now();
        po.setId(Uuid7.next(now));
        po.setCreatedAt(now);

        po.setAttempt(1);
        po.setStatus(JobAttemptStatus.CREATED);
        po.setStatusRevision(0L);

        po.setJobId(job.getId());
        po.setJobPlanId(plan.getId());

        po.setJobIid(plan.getIid());
        po.setStageIid(plan.getStageIid());
        po.setProjectId(pipe.getProjectId());
        po.setPipelineId(pipe.getId());

        po.setLatest(true);
        // NOT NULL columns with DB defaults: materialize them on create (attempts are returned to callers).
        po.setFailureAllowed(false);
        po.setManualConfirmedBy("");
        return po;
    }

    @Transactional(rollbackFor = Exception.class)
    public List<JobAttemptPO> createForRetry(List<JobState> states) {
        if (states.isEmpty()) {
            return List.of();
        }
        var jobIds = Lists.collect(states, JobState::jobId);
        var latest = dao.listLatestByJobIds(jobIds);
        if (latest.size() != jobIds.size()) {
            throw Errors.BAD_REQUEST.exception("Not all jobs has latest: {0}", jobIds);
        }
        var mapping = Maps.mapping(latest, JobAttemptPO::getJobId);
        var pos = Lists.collect(states, state ->
                constructRetry(mapping.get(state.jobId()), state.attempt())
        );
        dao.insert(pos);
        return pos;
    }

    private JobAttemptPO constructRetry(JobAttemptPO refer, int attempt) {
        var po = new JobAttemptPO();

        var now = Millis.now();
        po.setId(Uuid7.next(now));
        po.setCreatedAt(now);

        po.setAttempt(attempt);
        po.setStatus(JobAttemptStatus.CREATED);
        po.setStatusRevision(0L);

        po.setJobId(refer.getJobId());
        po.setJobIid(refer.getJobIid());
        po.setJobPlanId(refer.getJobPlanId());
        po.setStageIid(refer.getStageIid());
        po.setProjectId(refer.getProjectId());
        po.setPipelineId(refer.getPipelineId());

        po.setLatest(false);
        // NOT NULL columns with DB defaults: materialize them on create (attempts are returned to callers).
        po.setFailureAllowed(false);
        po.setManualConfirmedBy("");
        return po;
    }
}
