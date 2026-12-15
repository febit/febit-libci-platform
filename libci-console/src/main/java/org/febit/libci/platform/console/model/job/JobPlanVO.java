/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.job;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.engine.model.plan.JobDependency;
import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.common.domain.job.JobVar;
import org.febit.libci.platform.jmodel.po.JobPlanPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "iid",
})
public class JobPlanVO {

    private Long id;
    private Integer iid;
    private Long projectId;
    private Long pipelinePlanId;
    private Long gitRepoId;
    private String name;
    private String slug;
    private Integer stageIid;
    private String stage;
    private Integer matrixIid;
    private Integer matrixTotal;
    private Map<String, String> matrixVars;
    private JobSpec spec;
    private List<JobRelation> relations;
    private List<JobDependency> dependencies;
    private JobAttrs attrs;
    private Instant createdAt;
    private Instant updatedAt;

    public static JobPlanVO of(JobPlanPO po) {
        var vo = new JobPlanVO();
        vo.setId(po.getId());
        vo.setIid(po.getIid());
        vo.setProjectId(po.getProjectId());
        vo.setPipelinePlanId(po.getPipelinePlanId());
        vo.setGitRepoId(po.getGitRepoId());
        vo.setName(po.getName());
        vo.setSlug(po.getSlug());
        vo.setStageIid(po.getStageIid());
        vo.setStage(po.getStage());
        vo.setMatrixIid(po.getMatrixIid());
        vo.setMatrixTotal(po.getMatrixTotal());
        vo.setMatrixVars(toVarMap(po.getMatrixVars()));
        vo.setSpec(po.getSpec());
        vo.setRelations(po.getRelations());
        vo.setDependencies(po.getDependencies());
        vo.setAttrs(po.getAttrs());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        return vo;
    }

    private static @Nullable Map<String, String> toVarMap(@Nullable List<JobVar> vars) {
        if (vars == null) {
            return null;
        }
        var map = LinkedHashMap.<String, String>newLinkedHashMap(vars.size());
        for (var item : vars) {
            String value = switch (item) {
                case JobVar.Plain plain -> plain.value();
                case JobVar.Encrypted ignored -> null;
            };
            map.put(item.key(), value);
        }
        return map;
    }
}
