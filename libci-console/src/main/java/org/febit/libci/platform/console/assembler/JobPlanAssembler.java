/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.febit.lang.util.Maps;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.job.JobVar;
import org.febit.libci.platform.console.model.aware.JobPlanAware;
import org.febit.libci.platform.console.model.job.JobPlanVO;
import org.febit.libci.platform.console.model.job.JobVarVO;
import org.febit.libci.platform.console.model.lite.JobPlanLiteVO;
import org.febit.libci.platform.console.repository.dao.JobPlanDao;
import org.febit.libci.platform.jmodel.po.JobPlanPO;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

@Service
@lombok.RequiredArgsConstructor
public class JobPlanAssembler {

    private final JobPlanDao dao;

    public void fillAll(Collection<? extends JobPlanAware> jobs) {
        var ids = jobs.stream()
                .map(JobPlanAware::getJobPlanId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return;
        }
        var byId = Maps.mapping(
                Lists.collect(dao.listByIds(ids), JobPlanLiteVO::of),
                JobPlanLiteVO::getId
        );
        jobs.forEach(job -> job.setJobPlan(byId.get(job.getJobPlanId())));
    }

    public JobPlanVO vo(JobPlanPO po) {
        return JobPlanVO.of(po);
    }

    public List<JobPlanVO> vo(List<JobPlanPO> pos) {
        return Lists.collect(pos, JobPlanVO::of);
    }

    public Page<JobPlanVO> vo(Page<JobPlanPO> page) {
        return page.map(JobPlanVO::of);
    }

    public JobPlanLiteVO liteVO(JobPlanPO po) {
        return JobPlanLiteVO.of(po);
    }

    public List<JobPlanLiteVO> liteVO(List<JobPlanPO> pos) {
        return Lists.collect(pos, JobPlanLiteVO::of);
    }

    public List<JobVarVO> varsVO(List<JobVar> vars) {
        return Lists.collect(vars, JobVarVO::of);
    }
}
