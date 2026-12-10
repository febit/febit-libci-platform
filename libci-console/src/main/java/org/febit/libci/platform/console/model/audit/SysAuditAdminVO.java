/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.audit;

import org.febit.libci.platform.common.domain.audit.SysAuditObjectType;
import org.febit.libci.platform.common.domain.audit.SysAuditType;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.common.domain.operation.OperationAction;
import org.febit.libci.platform.common.domain.operation.OperationOutcome;
import org.febit.libci.platform.common.domain.operation.OperationSeverity;
import org.febit.libci.platform.jmodel.po.SysAuditPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@lombok.Getter
@lombok.Setter
public class SysAuditAdminVO {

    private UUID id;
    private SysAuditType type;
    private OperationAction action;
    private OperationOutcome outcome;
    private OperationSeverity severity;
    private ActorType actorType;
    @Nullable
    private String actorRef;
    @Nullable
    private String actorName;
    private SysAuditObjectType objectType;
    @Nullable
    private String objectId;
    @Nullable
    private String objectLabel;
    @Nullable
    private String sourceIp;
    private Instant createdAt;
    private Map<String, Object> data;

    public static SysAuditAdminVO of(SysAuditPO po, @Nullable String actorName) {
        var vo = new SysAuditAdminVO();
        vo.setId(po.getId());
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
