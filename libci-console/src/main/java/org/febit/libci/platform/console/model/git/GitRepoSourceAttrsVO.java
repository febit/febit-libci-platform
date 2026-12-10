/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.jmodel.po.GitRepoPO;

import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "repoId",
        "namespaceId",
})
public class GitRepoSourceAttrsVO {

    @Nullable
    private Long repoId;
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
    private String homeUrl;

    public static GitRepoSourceAttrsVO of(GitRepoPO po) {
        var vo = new GitRepoSourceAttrsVO();
        var attrs = po.getSourceAttrs();
        if (attrs != null) {
            vo.setRepoId(attrs.getRepoId());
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
