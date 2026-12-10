/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.domain.git.event.GitEventDecision;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.console.model.lite.PipelineLiteVO;
import org.febit.libci.platform.jmodel.po.GitEventLogPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

@lombok.Getter
@lombok.Setter
public class GitEventLogVO {

    private UUID id;
    private Long projectId;
    private Long repoId;
    private Long webhookId;
    @Nullable
    private GitEventKind kind;
    @Nullable
    private String ref;
    private GitEventDecision decision;
    private int responseHttpStatus;
    @Nullable
    private String responseError;
    @Nullable
    private String deliveryId;
    private UUID traceId;
    @Nullable
    private String originalKind;
    private Instant createdAt;
    @Nullable
    private Instant occurredAt;

    @Nullable
    private PipelineLiteVO pipeline;

    public static GitEventLogVO of(GitEventLogPO po) {
        var vo = new GitEventLogVO();
        vo.setId(po.getId());
        vo.setProjectId(po.getProjectId());
        vo.setRepoId(po.getRepoId());
        vo.setWebhookId(po.getWebhookId());
        vo.setKind(po.getKind());
        vo.setRef(po.getRef());
        vo.setDecision(po.getDecision());
        vo.setResponseHttpStatus(po.getResponseHttpStatus());
        vo.setResponseError(po.getResponseError());
        vo.setDeliveryId(po.getDeliveryId());
        vo.setTraceId(po.getTraceId());
        vo.setOriginalKind(po.getOriginalKind());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setOccurredAt(po.getOccurredAt());
        return vo;
    }
}
