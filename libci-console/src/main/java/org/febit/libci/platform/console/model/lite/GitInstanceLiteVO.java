/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.lite;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.jmodel.po.GitInstancePO;


@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "slug",
        "name",
})
public class GitInstanceLiteVO {

    private Long id;
    private String slug;
    private String name;

    private Boolean enabled;
    private Boolean quickLinkEnabled;
    private GitInstanceKind kind;

    public static GitInstanceLiteVO of(GitInstancePO entity) {
        var vo = new GitInstanceLiteVO();
        vo.setId(entity.getId());
        vo.setSlug(entity.getSlug());
        vo.setEnabled(entity.getEnabled());
        vo.setKind(entity.getKind());
        vo.setName(entity.getName());
        vo.setQuickLinkEnabled(entity.getQuickLinkEnabled());
        return vo;
    }
}
