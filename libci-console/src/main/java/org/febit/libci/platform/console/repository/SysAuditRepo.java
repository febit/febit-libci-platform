/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.lang.jackson.JacksonUtils;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.bus.OnAppEvent;
import org.febit.libci.platform.common.domain.audit.SysAuditEvent;
import org.febit.libci.platform.common.util.Millis;
import org.febit.libci.platform.common.util.Uuid7;
import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.audit.SysAuditFilter;
import org.febit.libci.platform.console.repository.dao.SysAuditDao;
import org.febit.libci.platform.jmodel.po.SysAuditPO;

import java.util.UUID;

@Repository
@lombok.RequiredArgsConstructor
public class SysAuditRepo {

    private final SysAuditDao dao;

    /**
     * REQUIRES_NEW: an audit entry must commit even when the source transaction rolls back.
     */
    @OnAppEvent
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void save(SysAuditEvent event) {
        var po = new SysAuditPO();

        var now = Millis.now();
        po.setId(Uuid7.next(now));
        po.setCreatedAt(now);

        po.setType(event.eventType());
        po.setAction(event.eventType().action());
        po.setOutcome(event.eventType().outcome());
        po.setSeverity(event.eventType().severity());
        var actor = event.actor();
        if (actor != null) {
            po.setActorType(actor.type());
            po.setActorRef(actor.identifier());
            po.setSourceIp(actor.sourceIp());
        }
        po.setObjectType(event.objectType());
        po.setObjectId(event.objectId());
        po.setObjectLabel(event.objectLabel());

        po.setData(JacksonUtils.toNamedMap(event.data()));

        dao.insert(po);
    }

    public KeysetPage<SysAuditPO, UUID> search(int size, SysAuditFilter form) {
        return KeysetPage.of(dao.keyset(size, form), size, SysAuditPO::getId);
    }

}
