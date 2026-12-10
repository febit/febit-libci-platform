/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.pipeline;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.console.model.aware.GitRepoAware;
import org.febit.libci.platform.console.model.aware.PipelinePlanAware;
import org.febit.libci.platform.console.model.aware.TriggeredByAware;
import org.febit.libci.platform.console.model.lite.GitRepoLiteVO;
import org.febit.libci.platform.console.model.lite.PipelinePlanLiteVO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.workflow.contract.model.StageStateVO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "iid",
})
public class PipelineVO implements PipelinePlanAware, GitRepoAware, TriggeredByAware {

    private Long id;
    private int iid;
    private Long projectId;
    private Long planId;
    private Long gitRepoId;
    private PipelineStatus status;
    private long statusRevision;
    private int stageCount;
    @Nullable
    private Instant startedAt;
    @Nullable
    private Instant completedAt;
    @Nullable
    private String failureReason;
    private Instant createdAt;
    private Instant updatedAt;
    @Nullable
    private Long du;
    private String triggeredBy;
    @Nullable
    private String triggeredByName;

    @Nullable
    private PipelinePlanLiteVO plan;
    @Nullable
    private GitRepoLiteVO gitRepo;
    @Nullable
    private List<StageStateVO> stageStates;

    public static PipelineVO of(PipelinePO po) {
        var vo = new PipelineVO();
        vo.setId(po.getId());
        vo.setPlanId(po.getPlanId());
        vo.setIid(po.getIid());
        vo.setProjectId(po.getProjectId());
        vo.setGitRepoId(po.getGitRepoId());
        vo.setStatus(po.getStatus());
        vo.setStatusRevision(po.getStatusRevision());
        vo.setStageCount(po.getStageCount());
        vo.setStartedAt(po.getStartedAt());
        vo.setCompletedAt(po.getCompletedAt());
        vo.setFailureReason(po.getFailureReason());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        vo.setTriggeredBy(po.getTriggeredBy());
        var startedAt = po.getStartedAt();
        var completedAt = po.getCompletedAt();
        if (startedAt != null && completedAt != null) {
            vo.setDu(completedAt.toEpochMilli() - startedAt.toEpochMilli());
        }
        return vo;
    }

    @Override
    public void setGitRepo(@Nullable GitRepoLiteVO gitRepo) {
        this.gitRepo = gitRepo;
    }

    @JsonIgnore
    @Override
    public @Nullable Long getPipelinePlanId() {
        return planId;
    }

    @Override
    public void setPipelinePlan(@Nullable PipelinePlanLiteVO plan) {
        this.plan = plan;
    }
}
