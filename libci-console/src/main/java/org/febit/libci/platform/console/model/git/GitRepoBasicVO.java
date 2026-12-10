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
        "name",
        "path",
})
public class GitRepoBasicVO {

    @Nullable
    private String name;
    private String path;
    @Nullable
    private String description;
    @Nullable
    private String cmdbUid;

    public static GitRepoBasicVO of(GitRepoPO po) {
        var vo = new GitRepoBasicVO();
        vo.setName(po.getName());
        vo.setPath(po.getPath());
        vo.setDescription(po.getDescription());
        vo.setCmdbUid(po.getCmdbUid());
        return vo;
    }
}
