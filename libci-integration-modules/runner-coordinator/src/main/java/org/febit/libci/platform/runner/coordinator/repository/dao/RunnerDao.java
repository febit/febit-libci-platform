/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository.dao;

import org.febit.boot.auth.AuthSubject;
import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.runner.RunnerInfo;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.RunnerPO;
import org.febit.libci.platform.jmodel.record.RunnerRecord;
import org.febit.libci.platform.jmodel.table.TRunner;

import java.time.Instant;

@Repository
public class RunnerDao extends BaseReadWriteDao<TRunner, RunnerPO, Long, RunnerRecord> {

    public RunnerDao(Configuration conf) {
        super(conf);
    }

    public boolean patch(Long id, RunnerInfo info, String fingerprint, AuthSubject subject) {
        var now = Instant.now();
        return dsl().update(T)
                .set(T.INFO, info)
                .set(T.INFO_FINGERPRINT, fingerprint)
                .set(T.UPDATED_BY, subject.identifier())
                .set(T.UPDATED_AT, now)
                .where(
                        T.ID.eq(id),
                        T.DEREGISTERED_AT.isNull()
                )
                .execute() == 1;
    }

    /**
     * Bind the token to one machine only while it is still unbound: two concurrent machines cannot both bind.
     */
    public boolean bindSystemId(Long id, String systemId, AuthSubject subject) {
        var now = Instant.now();
        return dsl().update(T)
                .set(T.SYSTEM_ID, systemId)
                .set(T.UPDATED_BY, subject.identifier())
                .set(T.UPDATED_AT, now)
                .where(
                        T.ID.eq(id),
                        T.DEREGISTERED_AT.isNull(),
                        T.SYSTEM_ID.isNull()
                )
                .execute() == 1;
    }

    public int countAll() {
        return dsl().fetchCount(T, T.DEREGISTERED_AT.isNull());
    }

    public int countByEnabled(boolean enabled) {
        return dsl().fetchCount(T,
                DSL.and(
                        T.DEREGISTERED_AT.isNull(),
                        T.ENABLED.eq(enabled)
                ));
    }
}
