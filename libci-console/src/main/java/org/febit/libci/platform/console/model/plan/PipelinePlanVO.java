/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.plan;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.platform.common.domain.pipeline.PipelinePlanOptions;
import org.febit.libci.platform.console.model.aware.GitRepoAware;
import org.febit.libci.platform.console.model.lite.GitRepoLiteVO;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.workflow.contract.model.StagePlanVO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "name",
})
public class PipelinePlanVO implements GitRepoAware {

    private Long id;
    private Long gitRepoId;
    @Nullable
    private GitRepoLiteVO gitRepo;
    private String ref;
    private String name;
    private String entry;
    private Integer stageCount;
    private Integer jobCount;
    @Nullable
    private List<StagePlanVO> stages;
    @Nullable
    private List<JobRelation> relations;
    @Nullable
    private Map<String, String> inputs;
    @Nullable
    private Map<String, String> declaredVars;
    @Nullable
    private PipelinePlanOptions options;
    private Instant createdAt;
    private Instant updatedAt;

    public static PipelinePlanVO of(PipelinePlanPO po) {
        var vo = new PipelinePlanVO();
        vo.setId(po.getId());
        vo.setGitRepoId(po.getGitRepoId());
        vo.setRef(po.getRef());
        vo.setName(po.getName());
        vo.setEntry(po.getEntry());
        vo.setStageCount(po.getStageCount());
        vo.setJobCount(po.getJobCount());
        vo.setStages(StagePlanVO.ofList(po.getStages()));
        vo.setRelations(po.getRelations());
        vo.setInputs(po.getInputs());
        vo.setDeclaredVars(po.getDeclaredVars());
        vo.setOptions(po.getOptions());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        return vo;
    }

}
