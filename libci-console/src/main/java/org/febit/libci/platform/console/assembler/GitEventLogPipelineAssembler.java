/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.util.MapCollectors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.git.GitEventLogVO;
import org.febit.libci.platform.console.model.lite.PipelineLiteVO;
import org.febit.libci.platform.console.repository.dao.PipelineDao;
import org.febit.libci.platform.console.repository.dao.PipelinePlanDao;
import org.febit.libci.platform.jmodel.po.PipelinePO;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class GitEventLogPipelineAssembler {

    private final PipelinePlanDao planDao;
    private final PipelineDao pipelineDao;

    public void fillAll(@Nullable Collection<GitEventLogVO> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        var eventIdsByRepo = rows.stream()
                .filter(row -> row.getRepoId() != null && row.getTraceId() != null)
                .collect(MapCollectors.groupingSet(
                        GitEventLogVO::getRepoId,
                        row -> row.getTraceId().toString()
                ));
        if (eventIdsByRepo.isEmpty()) {
            return;
        }

        var planIdsByRepo = new HashMap<Long, Map<String, Long>>();
        var planIds = new HashSet<Long>();
        for (var entry : eventIdsByRepo.entrySet()) {
            var plans = planDao.listByEventIds(entry.getKey(), entry.getValue());
            if (plans.isEmpty()) {
                continue;
            }
            var byEvent = HashMap.<String, Long>newHashMap(plans.size());
            for (var plan : plans) {
                byEvent.put(plan.getEventId(), plan.getId());
                planIds.add(plan.getId());
            }
            planIdsByRepo.put(entry.getKey(), byEvent);
        }
        if (planIds.isEmpty()) {
            return;
        }

        var firstByPlan = new HashMap<Long, PipelinePO>();
        for (var pipeline : pipelineDao.listByPlanIds(planIds)) {
            firstByPlan.putIfAbsent(pipeline.getPlanId(), pipeline);
        }

        for (var row : rows) {
            if (row.getRepoId() == null || row.getTraceId() == null) {
                continue;
            }
            var byEvent = planIdsByRepo.get(row.getRepoId());
            if (byEvent == null) {
                continue;
            }
            var planId = byEvent.get(row.getTraceId().toString());
            if (planId == null) {
                continue;
            }
            var pipeline = firstByPlan.get(planId);
            if (pipeline != null) {
                row.setPipeline(PipelineLiteVO.of(pipeline));
            }
        }
    }

}
