/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.job.JobVar;
import org.febit.libci.platform.console.repository.dao.JobPlanDao;
import org.febit.libci.platform.jmodel.po.JobPlanPO;

import org.jspecify.annotations.Nullable;

import java.util.List;

@Repository
@lombok.RequiredArgsConstructor
public class JobPlanRepo {

    private final JobPlanDao dao;

    public JobPlanPO require(Long id) {
        var po = dao.findById(id);
        Errors.NOT_FOUND.whenNull(po, "Job-plan not found: {0}", id);
        assert po != null;
        return po;
    }

    public JobPlanPO requireByJobId(Long jobId) {
        var po = dao.findByJobId(jobId);
        Errors.NOT_FOUND.whenNull(po, "Job-plan not found for job: {0}", jobId);
        assert po != null;
        return po;
    }

    @Nullable
    public Long findProjectIdById(Long id) {
        return dao.findProjectIdById(id);
    }

    public List<JobPlanPO> listLiteByIds(List<Long> ids) {
        return dao.listByIds(ids);
    }

    public List<JobVar> listVars(Long planId) {
        return require(planId).getVars();
    }

    public List<JobVar> listVarsByJobId(Long jobId) {
        return requireByJobId(jobId).getVars();
    }

    public List<JobPlanPO> listByPipelinePlanId(Long pipelinePlanId) {
        return dao.listByPipelinePlanId(pipelinePlanId);
    }
}
