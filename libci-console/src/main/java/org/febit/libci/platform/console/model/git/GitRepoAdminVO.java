/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.console.model.aware.GitInstanceAware;
import org.febit.libci.platform.console.model.aware.ProjectAware;
import org.febit.libci.platform.console.model.lite.GitInstanceLiteVO;
import org.febit.libci.platform.console.model.lite.ProjectLiteVO;
import org.febit.libci.platform.jmodel.po.GitRepoPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "name",
})
public class GitRepoAdminVO implements GitInstanceAware, ProjectAware {

    private Long id;
    private Long projectId;
    private Long instanceId;
    @Nullable
    private Long sourceRepoId;
    @Nullable
    private String name;
    private String path;
    @Nullable
    private Long namespaceId;
    @Nullable
    private String namespacePath;
    @Nullable
    private Long rootNamespaceId;
    @Nullable
    private String rootNamespacePath;
    @Nullable
    private Long orgId;
    @Nullable
    private String orgPath;
    @Nullable
    private String description;
    @Nullable
    private String cmdbUid;
    @Nullable
    private String defaultBranch;
    private Boolean archived;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    @Nullable
    private Instant deletedAt;
    @Nullable
    private String deletedBy;
    private String updatedBy;
    @Nullable
    private String homeUrl;
    @Nullable
    private String urlSsh;
    @Nullable
    private String urlHttp;
    @Nullable
    private String urlHttps;
    @Nullable
    private GitInstanceLiteVO instance;
    @Nullable
    private ProjectLiteVO project;

    public static GitRepoAdminVO of(GitRepoPO po) {
        var vo = new GitRepoAdminVO();
        vo.setId(po.getId());
        vo.setProjectId(po.getProjectId());
        vo.setInstanceId(po.getInstanceId());
        vo.setName(po.getName());
        vo.setPath(po.getPath());
        vo.setDescription(po.getDescription());
        vo.setCmdbUid(po.getCmdbUid());
        vo.setDefaultBranch(po.getDefaultBranch());
        vo.setArchived(po.getArchived());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        vo.setCreatedBy(po.getCreatedBy());
        vo.setUpdatedBy(po.getUpdatedBy());
        vo.setDeletedAt(po.getDeletedAt());
        vo.setDeletedBy(po.getDeletedBy());
        vo.setUrlSsh(po.getUrlSsh());
        vo.setUrlHttp(po.getUrlHttp());
        vo.setUrlHttps(po.getUrlHttps());
        var attrs = po.getSourceAttrs();
        if (attrs != null) {
            vo.setSourceRepoId(attrs.getRepoId());
            vo.setNamespaceId(attrs.getNamespaceId());
            vo.setNamespacePath(attrs.getNamespacePath());
            vo.setRootNamespaceId(attrs.getRootNamespaceId());
            vo.setRootNamespacePath(attrs.getRootNamespacePath());
            vo.setOrgId(attrs.getOrgId());
            vo.setOrgPath(attrs.getOrgPath());
            vo.setHomeUrl(attrs.getHomeUrl());
        }
        return vo;
    }
}
