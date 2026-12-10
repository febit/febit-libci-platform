/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.activity;

import org.febit.libci.platform.common.domain.activity.ProjectActivityObjectType;
import org.febit.libci.platform.common.domain.activity.ProjectActivityType;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.common.domain.operation.OperationAction;
import org.febit.libci.platform.common.domain.operation.OperationOutcome;
import org.febit.libci.platform.common.domain.operation.OperationSeverity;
import org.febit.libci.platform.jmodel.po.ProjectActivityPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@lombok.Getter
@lombok.Setter
public class ProjectActivityVO {

    private UUID id;
    private Long projectId;
    private ProjectActivityType type;
    private OperationAction action;
    private OperationOutcome outcome;
    private OperationSeverity severity;
    private ActorType actorType;
    @Nullable
    private String actorRef;
    @Nullable
    private String actorName;
    private ProjectActivityObjectType objectType;
    @Nullable
    private String objectId;
    @Nullable
    private String objectLabel;
    @Nullable
    private String sourceIp;
    private Instant createdAt;
    private Map<String, Object> data;

    public static ProjectActivityVO of(ProjectActivityPO po, @Nullable String actorName) {
        var vo = new ProjectActivityVO();
        vo.setId(po.getId());
        vo.setProjectId(po.getProjectId());
        vo.setType(po.getType());
        vo.setAction(po.getAction());
        vo.setOutcome(po.getOutcome());
        vo.setSeverity(po.getSeverity());
        vo.setActorType(po.getActorType());
        vo.setActorRef(po.getActorRef());
        vo.setActorName(actorName);
        vo.setObjectType(po.getObjectType());
        vo.setObjectId(po.getObjectId());
        vo.setObjectLabel(po.getObjectLabel());
        vo.setSourceIp(po.getSourceIp());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setData(po.getData());
        return vo;
    }
}
