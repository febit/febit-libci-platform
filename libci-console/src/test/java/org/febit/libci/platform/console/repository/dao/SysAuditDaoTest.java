/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.audit.SysAuditType;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.common.util.Uuid7;
import org.febit.libci.platform.console.model.audit.SysAuditFilter;
import org.febit.libci.platform.jmodel.po.SysAuditPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@RealPostgresTest
class SysAuditDaoTest {

    /**
     * id and created_at are application-supplied and must stay aligned (DB CHECK).
     */
    private static SysAuditPO row(SysAuditType type, String actorRef, Instant createdAt) {
        var po = new SysAuditPO();
        po.setId(Uuid7.next(createdAt));
        po.setCreatedAt(createdAt);
        po.setType(type);
        po.setAction(type.action());
        po.setOutcome(type.outcome());
        po.setSeverity(type.severity());
        po.setActorType(ActorType.USER);
        po.setActorRef(actorRef);
        po.setObjectType(type.objectType());
        return po;
    }

    @Test
    void keysetProbesOneRowBeyondSize(SysAuditDao dao) {
        var rows = List.of(
                row(SysAuditType.ACCOUNT_UPDATED, "tester", Instant.parse("2026-01-01T00:00:01Z")),
                row(SysAuditType.ACCOUNT_UPDATED, "tester", Instant.parse("2026-01-01T00:00:02Z")),
                row(SysAuditType.ACCOUNT_UPDATED, "tester", Instant.parse("2026-01-01T00:00:03Z")),
                row(SysAuditType.ACCOUNT_UPDATED, "tester", Instant.parse("2026-01-01T00:00:04Z")),
                row(SysAuditType.ACCOUNT_UPDATED, "tester", Instant.parse("2026-01-01T00:00:05Z"))
        );
        rows.forEach(po -> SeedData.insert(dao, po));
        var ids = rows.stream().map(SysAuditPO::getId).toList();

        var feed = dao.keyset(3, new SysAuditFilter());

        assertThat(feed).extracting(SysAuditPO::getId)
                .containsExactlyElementsOf(ids.reversed().subList(0, 4));
    }

    @Test
    void keysetFiltersByBeforeIdUuid(SysAuditDao dao) {
        var rows = List.of(
                row(SysAuditType.ACCOUNT_UPDATED, "tester", Instant.parse("2026-01-01T00:00:01Z")),
                row(SysAuditType.ACCOUNT_UPDATED, "tester", Instant.parse("2026-01-01T00:00:02Z")),
                row(SysAuditType.ACCOUNT_UPDATED, "tester", Instant.parse("2026-01-01T00:00:03Z"))
        );
        rows.forEach(po -> SeedData.insert(dao, po));
        var ids = rows.stream().map(SysAuditPO::getId).toList();

        var form = new SysAuditFilter();
        form.setBeforeId(ids.get(2));

        assertThat(dao.keyset(10, form)).extracting(SysAuditPO::getId)
                .containsExactly(ids.get(1), ids.get(0));
    }

    @Test
    void keysetAppliesFormConditions(SysAuditDao dao) {
        var rows = List.of(
                row(SysAuditType.ACCOUNT_CREATED, "tester", Instant.parse("2026-01-01T00:00:01Z")),
                row(SysAuditType.AUTH_LOGIN_FAILED, "tester", Instant.parse("2026-01-01T00:00:02Z")),
                row(SysAuditType.PERMISSION_GRANTED, "tester", Instant.parse("2026-01-01T00:00:03Z"))
        );
        rows.forEach(po -> SeedData.insert(dao, po));
        var form = new SysAuditFilter();
        form.setTypes(List.of(SysAuditType.AUTH_LOGIN_FAILED));

        var feed = dao.keyset(10, form);

        assertThat(feed).hasSize(1);
        assertThat(feed.getFirst().getType()).isEqualTo(SysAuditType.AUTH_LOGIN_FAILED);
    }

    @Test
    void timeRangeFilterPrunesByIdBounds(SysAuditDao dao) {
        var rows = List.of(
                row(SysAuditType.ACCOUNT_UPDATED, "tester", Instant.parse("2026-01-31T23:59:59Z")),
                row(SysAuditType.ACCOUNT_UPDATED, "tester", Instant.parse("2026-02-01T00:00:00Z")),
                row(SysAuditType.ACCOUNT_UPDATED, "tester", Instant.parse("2026-02-15T00:00:00Z")),
                row(SysAuditType.ACCOUNT_UPDATED, "tester", Instant.parse("2026-03-01T00:00:00Z")),
                row(SysAuditType.ACCOUNT_UPDATED, "tester", Instant.parse("2026-03-15T00:00:00Z"))
        );
        rows.forEach(po -> SeedData.insert(dao, po));

        var form = new SysAuditFilter();
        form.setFrom(Instant.parse("2026-02-01T00:00:00Z"));
        form.setTo(Instant.parse("2026-03-01T00:00:00Z"));

        assertThat(dao.keyset(10, form)).extracting(SysAuditPO::getId)
                .containsExactly(rows.get(2).getId());
    }
}
