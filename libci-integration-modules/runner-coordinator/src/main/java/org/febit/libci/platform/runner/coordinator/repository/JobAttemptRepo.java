/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.runner.coordinator.model.artifact.JobArtifactProjection;
import org.febit.libci.platform.runner.coordinator.repository.dao.JobAttemptDao;

import java.util.Collection;
import java.util.List;

@Repository
@lombok.RequiredArgsConstructor
public class JobAttemptRepo {

    private final JobAttemptDao dao;

    public JobAttemptPO require(JobAttemptStub stub) {
        var po = dao.find(stub);
        Errors.NOT_FOUND.whenNull(po, "Job-attempt not found: {0}", stub);
        assert po != null;
        return po;
    }

    public JobAttemptPO require(Long jobId, Integer attempt) {
        var po = dao.findByAttempt(jobId, attempt);
        Errors.NOT_FOUND.whenNull(po, "Job-attempt not found: {0}#{1}", jobId, attempt);
        assert po != null;
        return po;
    }

    public JobAttemptStatus requireStatus(Long jobId, Integer attempt) {
        var status = dao.findStatusByAttempt(jobId, attempt);
        Errors.NOT_FOUND.whenNull(status, "Job-attempt not found: {0}#{1}", jobId, attempt);
        assert status != null;
        return status;
    }

    public List<JobArtifactProjection> listForDependencyArtifacts(
            Long pipelineId, Integer stageIid, Collection<Integer> jobIids
    ) {
        return dao.listForDependencyArtifacts(pipelineId, stageIid, jobIids);
    }
}
