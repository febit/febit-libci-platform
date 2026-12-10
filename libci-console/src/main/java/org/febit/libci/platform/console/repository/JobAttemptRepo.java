/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.lang.util.Maps;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.console.repository.dao.JobAttemptDao;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

@Repository
@lombok.RequiredArgsConstructor
public class JobAttemptRepo {

    private final JobAttemptDao dao;

    @Nullable
    public Long findProjectIdById(UUID id) {
        return dao.findProjectIdById(id);
    }

    public List<JobAttemptPO> listByJobId(Long jobId) {
        return dao.listByJobId(jobId);
    }

    @Nullable
    public JobAttemptStatus findStatusByJobIdAndAttempt(Long jobId, int attempt) {
        return dao.findStatusByJobIdAndAttempt(jobId, attempt);
    }

    @Nullable
    public JobAttemptPO findByJobIdAndAttempt(Long jobId, Integer attempt) {
        return dao.findByJobIdAndAttempt(jobId, attempt);
    }

    @Nullable
    public JobAttemptPO latestByJobId(Long jobId) {
        var list = dao.listLatestByJobIds(List.of(jobId));
        return list.isEmpty() ? null : list.getFirst();
    }

    public Map<Long, JobAttemptPO> listLatestByJobIds(Collection<Long> jobIds) {
        var pos = dao.listLatestByJobIds(jobIds);
        if (pos.isEmpty()) {
            return Map.of();
        }
        return Maps.mapping(pos, JobAttemptPO::getJobId, Function.identity());
    }

    public List<JobAttemptPO> listLatestByPipelineId(Long pipelineId) {
        return dao.listLatestByPipelineId(pipelineId);
    }

}
