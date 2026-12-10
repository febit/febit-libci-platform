/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.lite;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.console.model.aware.GitRepoAware;
import org.febit.libci.platform.console.model.aware.PipelinePlanAware;
import org.febit.libci.platform.jmodel.po.PipelinePO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "iid",
})
public class PipelineLiteVO implements PipelinePlanAware, GitRepoAware {

    private Long id;
    private Long planId;
    private Integer iid;
    private Long gitRepoId;
    private PipelineStatus status;
    private Integer stageCount;
    @Nullable
    private Instant startedAt;
    @Nullable
    private Instant completedAt;
    @Nullable
    private String failureReason;
    private Instant createdAt;

    @Nullable
    private PipelinePlanLiteVO plan;
    @Nullable
    private GitRepoLiteVO gitRepo;

    public static PipelineLiteVO of(PipelinePO po) {
        var vo = new PipelineLiteVO();
        vo.setId(po.getId());
        vo.setPlanId(po.getPlanId());
        vo.setIid(po.getIid());
        vo.setGitRepoId(po.getGitRepoId());
        vo.setStatus(po.getStatus());
        vo.setStageCount(po.getStageCount());
        vo.setStartedAt(po.getStartedAt());
        vo.setCompletedAt(po.getCompletedAt());
        vo.setFailureReason(po.getFailureReason());
        vo.setCreatedAt(po.getCreatedAt());
        return vo;
    }

    @JsonIgnore
    @Override
    public @Nullable Long getPipelinePlanId() {
        return planId;
    }

    @JsonIgnore
    @Override
    public void setPipelinePlan(PipelinePlanLiteVO plan) {
        this.plan = plan;
    }

}
