/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.engine.model.plan.PipelinePlan;
import org.febit.libci.engine.var.VarsHeap;
import org.febit.libci.platform.common.domain.Traits;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.workflow.repository.*;
import org.febit.libci.platform.workflow.support.Vars;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_REPO_ID;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class PipelineInitializer {

    private final PipelinePlanRepo planRepo;
    private final GitCommitRepo gitCommitRepo;
    private final JobPlanRepo jobPlanRepo;

    private final PipelineRepo repo;
    private final JobAttemptRepo attemptRepo;
    private final StageRepo stageRepo;
    private final JobRepo jobRepo;

    @Transactional(rollbackFor = Exception.class)
    public SaveResult savePlan(PipelinePlan plan, VarsHeap<?> inputs) {
        var traceId = Vars.traceId(inputs);
        if (traceId != null) {
            var existed = findExisting(inputs, traceId);
            if (existed != null) {
                log.debug("[Workflow] pipeline found by traceId pipeline={}", Traits.of(existed));
                return new SaveResult(existed, false);
            }
        }
        gitCommitRepo.ensure(LIBCI_GIT_REPO_ID.requireLong(inputs), inputs);
        var inserted = planRepo.insertIgnore(plan, inputs);
        if (!inserted.created()) {
            log.debug("[Workflow] pipeline plan created concurrently, reusing pipeline={}", Traits.of(inserted.plan()));
            return new SaveResult(inserted.plan(), false);
        }
        var po = inserted.plan();
        log.debug("[Workflow] pipeline stored pipeline={}", Traits.of(po));
        var jobs = jobPlanRepo.create(po, plan.jobs());
        for (var job : jobs) {
            log.debug("[Workflow] job stored job={}", Traits.of(job));
        }
        return new SaveResult(po, true);
    }

    @Nullable
    private PipelinePlanPO findExisting(VarsHeap<?> inputs, String eventId) {
        return planRepo.findByEventId(LIBCI_GIT_REPO_ID.requireLong(inputs), eventId);
    }

    @Transactional(rollbackFor = Exception.class)
    public PipelinePO init(Long planId) {
        var plan = planRepo.require(planId);
        var jobPlans = jobPlanRepo.listByPipelinePlanId(plan.getId());

        var po = repo.create(plan);
        var stages = stageRepo.create(po, plan);
        var jobs = jobRepo.create(po, jobPlans);
        var attempts = attemptRepo.createAttempts(po, jobs);
        log.info(
                "[Workflow] Pipeline created pipeline={} stages={} jobs={} attempts={}",
                Traits.of(po), stages.size(), jobs.size(), attempts.size()
        );
        return po;
    }

    public record SaveResult(PipelinePlanPO plan, boolean created) {
    }
}
