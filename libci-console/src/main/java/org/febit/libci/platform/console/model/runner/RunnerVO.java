/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.runner;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.runner.RunnerAccessLevel;
import org.febit.libci.platform.common.domain.runner.RunnerInfo;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.console.model.aware.GitRepoAware;
import org.febit.libci.platform.console.model.aware.ProjectAware;
import org.febit.libci.platform.console.model.lite.GitRepoLiteVO;
import org.febit.libci.platform.console.model.lite.ProjectLiteVO;
import org.febit.libci.platform.jmodel.po.RunnerPO;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "name",
})
public class RunnerVO implements ProjectAware, GitRepoAware {

    private Long id;
    @Nullable
    private String name;
    @Nullable
    private String systemId;
    private RunnerScope scope;
    @Nullable
    private Long projectId;
    @Nullable
    private Long gitRepoId;
    @Nullable
    private RunnerAccessLevel accessLevel;
    private Boolean locked;
    private Boolean runUntagged;
    private Boolean enabled;
    @Nullable
    private Integer timeoutMaxSec;
    @Schema(description = "Agent-reported; read-only for the console")
    @Nullable
    private RunnerInfo info;
    @Nullable
    private List<String> tags;
    @Nullable
    private String description;
    @Nullable
    private String maintenanceNote;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    @Nullable
    private String createdByName;
    private String updatedBy;
    @Nullable
    private Instant deregisteredAt;
    @Nullable
    private String deregisteredBy;
    @Nullable
    private ProjectLiteVO project;
    @Nullable
    private GitRepoLiteVO gitRepo;

    public static RunnerVO of(RunnerPO po) {
        var vo = new RunnerVO();
        vo.setId(po.getId());
        vo.setName(po.getName());
        vo.setSystemId(po.getSystemId());
        vo.setScope(po.getScope());
        vo.setProjectId(po.getProjectId());
        vo.setGitRepoId(po.getGitRepoId());
        vo.setAccessLevel(po.getAccessLevel());
        vo.setLocked(po.getLocked());
        vo.setRunUntagged(po.getRunUntagged());
        vo.setEnabled(po.getEnabled());
        vo.setTimeoutMaxSec(po.getTimeoutMaxSec());
        vo.setInfo(po.getInfo());
        vo.setTags(po.getTags());
        vo.setDescription(po.getDescription());
        vo.setMaintenanceNote(po.getMaintenanceNote());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        vo.setCreatedBy(po.getCreatedBy());
        vo.setUpdatedBy(po.getUpdatedBy());
        vo.setDeregisteredAt(po.getDeregisteredAt());
        vo.setDeregisteredBy(po.getDeregisteredBy());
        return vo;
    }

}
