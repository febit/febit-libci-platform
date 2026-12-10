/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.ci.ProtectedRef;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;

import org.jspecify.annotations.Nullable;

import java.util.List;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "webhookId",
        "name",
})
public class GitWebhookConfigVO {

    private Long webhookId;
    private String name;
    @Nullable
    private List<GitEventKind> events;
    @Nullable
    private List<ProtectedRef> refsInclude;
    @Nullable
    private List<ProtectedRef> refsExclude;

    public static GitWebhookConfigVO of(GitWebhookPO po) {
        var vo = new GitWebhookConfigVO();
        vo.setWebhookId(po.getId());
        vo.setName(po.getName());
        vo.setEvents(po.getEvents());
        vo.setRefsInclude(po.getRefsInclude());
        vo.setRefsExclude(po.getRefsExclude());
        return vo;
    }
}
