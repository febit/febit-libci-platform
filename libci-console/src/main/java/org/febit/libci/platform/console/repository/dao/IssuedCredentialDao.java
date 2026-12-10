/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.common.jooq.BaseCrudDao;
import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.jmodel.po.IssuedCredentialPO;
import org.febit.libci.platform.jmodel.record.IssuedCredentialRecord;
import org.febit.libci.platform.jmodel.table.TIssuedCredential;

import java.time.Instant;
import java.util.List;

@Repository
public class IssuedCredentialDao
        extends BaseCrudDao<TIssuedCredential, IssuedCredentialPO, Long, IssuedCredentialRecord> {

    public IssuedCredentialDao(Configuration conf) {
        super(conf);
    }

    public List<IssuedCredentialPO> listByScope(IssuedCredentialScope scopeType, String scopeId) {
        return listBy(
                T.SCOPE_TYPE.eq(scopeType),
                T.SCOPE_ID.eq(scopeId)
        );
    }

    public List<IssuedCredentialPO> listExpiringWithin(Instant now, Instant before) {
        return listBy(
                T.EXPIRES_AT.gt(now),
                T.EXPIRES_AT.lt(before),
                T.REVOKED_AT.isNull()
        );
    }
}
