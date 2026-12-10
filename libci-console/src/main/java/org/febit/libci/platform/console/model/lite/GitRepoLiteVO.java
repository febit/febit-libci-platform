/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.lite;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.console.model.aware.GitInstanceAware;
import org.febit.libci.platform.jmodel.po.GitRepoPO;

import org.jspecify.annotations.Nullable;


@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "name",
})
public class GitRepoLiteVO implements GitInstanceAware {

    private Long id;
    private Long projectId;
    private Long instanceId;
    @Nullable
    private GitInstanceLiteVO instance;
    @Nullable
    private String name;
    private String path;

    public static GitRepoLiteVO of(GitRepoPO po) {
        var vo = new GitRepoLiteVO();
        vo.setId(po.getId());
        vo.setProjectId(po.getProjectId());
        vo.setInstanceId(po.getInstanceId());
        vo.setName(po.getName());
        vo.setPath(po.getPath());
        return vo;
    }
}
