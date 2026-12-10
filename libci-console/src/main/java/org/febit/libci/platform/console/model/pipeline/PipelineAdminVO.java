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
import org.febit.libci.platform.console.model.aware.ProjectAware;
import org.febit.libci.platform.console.model.aware.TriggeredByAware;
import org.febit.libci.platform.console.model.lite.GitRepoLiteVO;
import org.febit.libci.platform.console.model.lite.PipelinePlanLiteVO;
import org.febit.libci.platform.console.model.lite.ProjectLiteVO;
import org.febit.libci.platform.jmodel.po.PipelinePO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "iid",
        "project",
})
public class PipelineAdminVO implements PipelinePlanAware, GitRepoAware, ProjectAware, TriggeredByAware {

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
    private String triggeredBy;
    @Nullable
    private String triggeredByName;
    @Nullable
    private PipelinePlanLiteVO plan;
    @Nullable
    private GitRepoLiteVO gitRepo;
    @Nullable
    private ProjectLiteVO project;

    public static PipelineAdminVO of(PipelinePO po) {
        var vo = new PipelineAdminVO();
        vo.setId(po.getId());
        vo.setIid(po.getIid());
        vo.setProjectId(po.getProjectId());
        vo.setPlanId(po.getPlanId());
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
        return vo;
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

    @Override
    public void setProject(@Nullable ProjectLiteVO project) {
        this.project = project;
    }
}
