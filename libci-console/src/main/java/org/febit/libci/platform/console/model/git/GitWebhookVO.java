/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.domain.ci.ProtectedRef;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Non-sensitive config only; the access token is served by its dedicated endpoint")
@lombok.Getter
@lombok.Setter
public class GitWebhookVO {
    private Long webhookId;
    private Long repoId;
    private Long projectId;
    private String name;
    private Boolean enabled;
    private List<GitEventKind> events;
    private List<ProtectedRef> refsInclude;
    private List<ProtectedRef> refsExclude;
    private String url;

    public static GitWebhookVO of(GitWebhookPO po) {
        var vo = new GitWebhookVO();
        vo.setWebhookId(po.getId());
        vo.setRepoId(po.getRepoId());
        vo.setProjectId(po.getProjectId());
        vo.setName(po.getName());
        vo.setEnabled(po.getEnabled());
        vo.setEvents(po.getEvents());
        vo.setRefsInclude(po.getRefsInclude());
        vo.setRefsExclude(po.getRefsExclude());
        return vo;
    }
}
