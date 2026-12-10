/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.console.model.audit.SysAuditFilter;
import org.febit.libci.platform.jmodel.po.SysAuditPO;
import org.febit.libci.platform.jmodel.record.SysAuditRecord;
import org.febit.libci.platform.jmodel.table.TSysAudit;

import java.util.List;
import java.util.UUID;

@Repository
public class SysAuditDao
        extends BaseReadWriteDao<TSysAudit, SysAuditPO, UUID, SysAuditRecord> {

    public SysAuditDao(Configuration conf) {
        super(conf);
    }

    public List<SysAuditPO> keyset(int size, SysAuditFilter form) {
        return dsl().selectFrom(T)
                .where(form.toConditions(dsl()))
                .orderBy(T.ID.desc())
                .limit(size + 1)
                .fetchInto(SysAuditPO.class);
    }
}
