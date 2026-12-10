/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.job;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.console.model.aware.JobAware;
import org.febit.libci.platform.console.model.lite.GitRepoLiteVO;
import org.febit.libci.platform.console.model.lite.JobAttemptLiteVO;
import org.febit.libci.platform.console.model.lite.JobPlanLiteVO;
import org.febit.libci.platform.console.model.lite.PipelineLiteVO;
import org.febit.libci.platform.console.model.lite.PipelinePlanLiteVO;
import org.febit.libci.platform.console.model.lite.ProjectLiteVO;
import org.febit.libci.platform.jmodel.po.JobPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "iid",
})
public class JobVO implements JobAware {

    private Long id;
    private Long projectId;
    private Long gitRepoId;
    private Long pipelineId;
    private Long pipelinePlanId;
    private Long jobPlanId;
    private Integer iid;
    @Nullable
    private String name;
    private Instant createdAt;

    @Nullable
    private JobPlanLiteVO jobPlan;
    @Nullable
    private ProjectLiteVO project;
    @Nullable
    private GitRepoLiteVO gitRepo;
    @Nullable
    private PipelineLiteVO pipeline;
    @Nullable
    private PipelinePlanLiteVO pipelinePlan;
    @Nullable
    private JobAttemptLiteVO latestAttempt;

    public static JobVO of(JobPO po) {
        var vo = new JobVO();
        vo.setId(po.getId());
        vo.setProjectId(po.getProjectId());
        vo.setGitRepoId(po.getGitRepoId());
        vo.setPipelineId(po.getPipelineId());
        vo.setPipelinePlanId(po.getPipelinePlanId());
        vo.setJobPlanId(po.getJobPlanId());
        vo.setIid(po.getIid());
        vo.setName(po.getName());
        vo.setCreatedAt(po.getCreatedAt());
        return vo;
    }

    @Override
    public void setPipeline(@Nullable PipelineLiteVO pipeline) {
        this.pipeline = pipeline;
    }

    @Override
    public void setPipelinePlan(@Nullable PipelinePlanLiteVO pipelinePlan) {
        this.pipelinePlan = pipelinePlan;
    }
}
