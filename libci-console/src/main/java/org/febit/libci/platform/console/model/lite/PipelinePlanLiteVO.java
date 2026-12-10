/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.lite;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.pipeline.PipelineSource;
import org.febit.libci.platform.console.model.aware.GitCommitAware;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.workflow.contract.model.StagePlanVO;

import org.jspecify.annotations.Nullable;

import java.util.List;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "name",
})
public class PipelinePlanLiteVO implements GitCommitAware {

    private Long id;
    private Long gitRepoId;
    private String ref;
    private String commitSha;
    private String commitTitle;
    private String name;
    @Nullable
    private PipelineSource source;
    private String entry;
    private Integer stageCount;
    private Integer jobCount;
    @Nullable
    private List<StagePlanVO> stages;
    @Nullable
    private GitCommitLiteVO gitCommit;

    public static PipelinePlanLiteVO of(PipelinePlanPO po) {
        var vo = new PipelinePlanLiteVO();
        vo.setId(po.getId());
        vo.setGitRepoId(po.getGitRepoId());
        vo.setRef(po.getRef());
        vo.setCommitSha(po.getCommitSha());
        vo.setCommitTitle(po.getCommitTitle());
        vo.setName(po.getName());
        vo.setSource(po.getSource());
        vo.setEntry(po.getEntry());
        vo.setStageCount(po.getStageCount());
        vo.setJobCount(po.getJobCount());
        vo.setStages(StagePlanVO.ofList(po.getStages()));
        return vo;
    }
}
