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

import org.febit.libci.platform.console.model.aware.JobAttemptAware;
import org.febit.libci.platform.console.model.lite.JobAttemptLiteVO;
import org.febit.libci.platform.console.repository.dao.JobAttemptDao;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;

import java.util.Collection;
import java.util.List;

@Service
@lombok.RequiredArgsConstructor
public class JobAttemptAssembler {

    private final JobAttemptDao dao;
    private final RunnerAssembler runnerAssembler;

    public void fillAll(Collection<? extends JobAttemptAware> jobs) {
        if (jobs.isEmpty()) {
            return;
        }
        var latestByJobId = Maps.mapping(
                dao.listLatestByJobIds(jobs.stream().map(JobAttemptAware::getId).toList()),
                JobAttemptPO::getJobId,
                JobAttemptLiteVO::of
        );
        runnerAssembler.fillAll(latestByJobId.values());
        jobs.forEach(job -> job.setLatestAttempt(latestByJobId.get(job.getId())));
    }

    public JobAttemptLiteVO vo(JobAttemptPO po) {
        var vo = JobAttemptLiteVO.of(po);
        runnerAssembler.fill(vo);
        return vo;
    }

    public List<JobAttemptLiteVO> vo(List<JobAttemptPO> pos) {
        var vos = Lists.collect(pos, JobAttemptLiteVO::of);
        runnerAssembler.fillAll(vos);
        return vos;
    }

    public Page<JobAttemptLiteVO> vo(Page<JobAttemptPO> page) {
        var result = page.map(JobAttemptLiteVO::of);
        runnerAssembler.fillAll(result.getRows());
        return result;
    }

    public JobAttemptLiteVO liteVO(JobAttemptPO po) {
        return vo(po);
    }

    public List<JobAttemptLiteVO> liteVO(List<JobAttemptPO> pos) {
        return vo(pos);
    }

    public Page<JobAttemptLiteVO> liteVO(Page<JobAttemptPO> page) {
        return vo(page);
    }
}
