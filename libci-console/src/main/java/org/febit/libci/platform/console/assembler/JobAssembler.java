/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.aware.JobAware;
import org.febit.libci.platform.console.model.job.JobAdminVO;
import org.febit.libci.platform.console.model.job.JobVO;
import org.febit.libci.platform.jmodel.po.JobPO;

import java.util.Collection;
import java.util.List;

@Service
@lombok.RequiredArgsConstructor
public class JobAssembler {

    private final JobPlanAssembler jobPlanAssembler;
    private final JobAttemptAssembler jobAttemptAssembler;
    private final ProjectAssembler projectAssembler;
    private final GitRepoAssembler repoAssembler;
    private final PipelineAssembler pipelineAssembler;
    private final PipelinePlanAssembler pipelinePlanAssembler;

    public JobVO vo(JobPO po) {
        var vo = JobVO.of(po);
        fillAll(List.of(vo));
        return vo;
    }

    public List<JobVO> vo(List<JobPO> pos) {
        var vos = Lists.collect(pos, JobVO::of);
        fillAll(vos);
        return vos;
    }

    public Page<JobVO> vo(Page<JobPO> page) {
        var result = page.map(JobVO::of);
        fillAll(result.getRows());
        return result;
    }

    public JobAdminVO adminVO(JobPO po) {
        var vo = JobAdminVO.of(po);
        fillAll(List.of(vo));
        return vo;
    }

    public List<JobAdminVO> adminVO(List<JobPO> pos) {
        var vos = Lists.collect(pos, JobAdminVO::of);
        fillAll(vos);
        return vos;
    }

    public KeysetPage<JobAdminVO, Long> adminVO(KeysetPage<JobPO, Long> page) {
        return new KeysetPage<>(adminVO(page.rows()), page.nextAfter());
    }

    private void fillAll(Collection<? extends JobAware> vos) {
        if (vos.isEmpty()) {
            return;
        }
        jobPlanAssembler.fillAll(vos);
        jobAttemptAssembler.fillAll(vos);
        projectAssembler.fillAll(vos);
        repoAssembler.fillAll(vos);
        pipelineAssembler.fillAll(vos);
        pipelinePlanAssembler.fillAll(vos);
    }
}
