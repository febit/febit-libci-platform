/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.febit.boot.util.Errors;
import org.febit.lang.util.MapCollectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.engine.model.plan.PipelinePlan;
import org.febit.libci.engine.var.VarOrigin;
import org.febit.libci.engine.var.VarsHeap;
import org.febit.libci.platform.common.domain.pipeline.PipelinePlanOptions;
import org.febit.libci.platform.common.domain.pipeline.PipelineSource;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.workflow.model.WorkflowErrors;
import org.febit.libci.platform.workflow.repository.dao.PipelinePlanDao;
import org.febit.libci.platform.workflow.support.Vars;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.febit.lang.util.Defaults.nvl;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_REF_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_SHA;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_TITLE;
import static org.febit.libci.engine.predefined.Predefined.CI_CONFIG_PATH;
import static org.febit.libci.engine.predefined.Predefined.CI_PIPELINE_SOURCE;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_REPO_ID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_PROJECT_ID;

@Repository
@lombok.RequiredArgsConstructor
public class PipelinePlanRepo {

    private final PipelinePlanDao dao;

    private static Map<String, String> collectVars(VarsHeap<?> vars, @Nullable VarOrigin phase) {
        return vars.entries().stream()
                .filter(e -> phase == null || e.origin() == phase)
                .collect(MapCollectors.overwriting(
                        VarsHeap.Entry::name,
                        VarsHeap.Entry::expanded,
                        LinkedHashMap::new
                ));
    }

    public PipelinePlanPO require(Long id) {
        var po = dao.findById(id);
        Errors.NOT_FOUND.whenNull(po, "Pipeline-plan not found: {0}", id);
        assert po != null;
        return po;
    }

    @Nullable
    public PipelinePlanPO find(Long id) {
        return dao.findById(id);
    }

    @Nullable
    public PipelinePlanPO findByEventId(Long gitRepoId, String eventId) {
        return dao.findByEventId(gitRepoId, eventId);
    }

    public record InsertResult(PipelinePlanPO plan, boolean created) {
    }

    @Transactional(rollbackFor = Exception.class)
    public InsertResult insertIgnore(PipelinePlan plan, VarsHeap<?> inputs) {
        var po = buildPO(plan, inputs);
        dao.insert(po);
        if (po.getId() != null) {
            return new InsertResult(po, true);
        }
        var existing = dao.findByEventId(po.getGitRepoId(), po.getEventId());
        if (existing == null) {
            throw WorkflowErrors.WORKFLOW_PLAN_CONFLICT.exception(
                    "Pipeline plan conflict: this event already has a pipeline; retry with the same event id");
        }
        return new InsertResult(existing, false);
    }

    private PipelinePlanPO buildPO(PipelinePlan plan, VarsHeap<?> inputs) {
        var po = new PipelinePlanPO();
        fillSource(po, inputs);
        fillStructure(po, plan);
        po.setInputs(collectVars(inputs, VarOrigin.CUSTOM));
        po.setDeclaredVars(collectVars(plan.run().pipelineVars(), null));
        po.setCreatedAt(Instant.now());
        return po;
    }

    private void fillSource(PipelinePlanPO po, VarsHeap<?> inputs) {
        po.setEntry(CI_CONFIG_PATH.require(inputs));
        po.setRef(CI_COMMIT_REF_NAME.require(inputs));
        po.setProjectId(LIBCI_PROJECT_ID.requireLong(inputs));
        po.setEventId(Vars.traceId(inputs));
        po.setGitRepoId(LIBCI_GIT_REPO_ID.requireLong(inputs));
        po.setCommitSha(CI_COMMIT_SHA.require(inputs));
        po.setCommitTitle(CI_COMMIT_TITLE.require(inputs));
        po.setSource(PipelineSource.of(CI_PIPELINE_SOURCE.require(inputs)));
    }

    private void fillStructure(PipelinePlanPO po, PipelinePlan plan) {
        po.setStageCount(plan.stages().size());
        po.setJobCount(plan.jobs().size());
        po.setStages(plan.stages());
        po.setRelations(plan.relations());

        var workflow = plan.run().workflow();
        po.setName(nvl(workflow.name(), ""));
        var options = new PipelinePlanOptions();
        options.setAutoCancel(workflow.autoCancel());
        po.setOptions(options);
    }
}
