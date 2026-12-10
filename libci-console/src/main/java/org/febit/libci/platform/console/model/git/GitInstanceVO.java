/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.git.GitInstanceBaseUrls;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import io.swagger.v3.oas.annotations.media.Schema;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "slug",
        "name",
})
@Schema(description = "Public instance details for repository URL derivation")
public class GitInstanceVO {

    private Long id;
    private String slug;
    private Boolean enabled;
    private GitInstanceKind kind;
    private String name;
    private GitInstanceBaseUrls baseUrls;

    public static GitInstanceVO of(GitInstancePO po) {
        var vo = new GitInstanceVO();
        vo.setId(po.getId());
        vo.setSlug(po.getSlug());
        vo.setEnabled(po.getEnabled());
        vo.setKind(po.getKind());
        vo.setName(po.getName());
        vo.setBaseUrls(po.getBaseUrls());
        return vo;
    }
}
