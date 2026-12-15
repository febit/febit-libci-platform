/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Repository;

import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.runner.coordinator.repository.dao.JobPlanDao;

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

    public JobPlanPO requireByJobId(long jobId) {
        var po = dao.findByJobId(jobId);
        Errors.NOT_FOUND.whenNull(po, "Job not found: {0}", jobId);
        assert po != null;
        return po;
    }

    public JobSpec requireSpecBy(JobStub stub) {
        var spec = dao.findSpecBy(stub);
        Errors.NOT_FOUND.whenNull(spec, "Job-spec not found by: {0}", stub);
        assert spec != null;
        return spec;
    }
}
