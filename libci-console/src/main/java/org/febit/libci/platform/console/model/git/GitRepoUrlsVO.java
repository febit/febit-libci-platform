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
        "ssh",
        "http",
        "https",
})
public class GitRepoUrlsVO {

    @Nullable
    private String ssh;
    @Nullable
    private String http;
    @Nullable
    private String https;

    public static GitRepoUrlsVO of(GitRepoPO po) {
        var vo = new GitRepoUrlsVO();
        vo.setSsh(po.getUrlSsh());
        vo.setHttp(po.getUrlHttp());
        vo.setHttps(po.getUrlHttps());
        return vo;
    }
}
