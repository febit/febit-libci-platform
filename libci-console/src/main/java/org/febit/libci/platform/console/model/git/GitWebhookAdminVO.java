/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.jmodel.po.GitWebhookPO;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "webhookId",
        "name",
})
public class GitWebhookAdminVO extends GitWebhookVO {

    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;

    public static GitWebhookAdminVO of(GitWebhookPO po) {
        var vo = new GitWebhookAdminVO();
        vo.setWebhookId(po.getId());
        vo.setRepoId(po.getRepoId());
        vo.setProjectId(po.getProjectId());
        vo.setName(po.getName());
        vo.setEnabled(po.getEnabled());
        vo.setEvents(po.getEvents());
        vo.setRefsInclude(po.getRefsInclude());
        vo.setRefsExclude(po.getRefsExclude());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        vo.setCreatedBy(po.getCreatedBy());
        vo.setUpdatedBy(po.getUpdatedBy());
        return vo;
    }
}
