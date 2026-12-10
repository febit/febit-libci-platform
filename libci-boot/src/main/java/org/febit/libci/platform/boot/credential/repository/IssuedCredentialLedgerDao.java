/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.credential.repository;

import org.febit.boot.auth.AuthSubject;
import org.jooq.Configuration;
import org.jooq.Sequence;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.IssuedCredentialPO;
import org.febit.libci.platform.jmodel.record.IssuedCredentialRecord;
import org.febit.libci.platform.jmodel.table.TIssuedCredential;

import java.time.Instant;
import java.util.List;

@Repository
public class IssuedCredentialLedgerDao
        extends BaseReadWriteDao<TIssuedCredential, IssuedCredentialPO, Long, IssuedCredentialRecord> {

    private static final Sequence<Long> ID_SEQUENCE =
            DSL.sequence(DSL.name("iam", "issued_credential_id_seq"), SQLDataType.BIGINT);

    public IssuedCredentialLedgerDao(Configuration conf) {
        super(conf);
    }

    public Long nextId() {
        return dsl().nextval(ID_SEQUENCE);
    }

    public int revoke(Long id, AuthSubject auth) {
        return dsl().update(T)
                .set(T.REVOKED_AT, Instant.now())
                .set(T.REVOKED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.REVOKED_AT.isNull()
                )
                .execute();
    }

    public int revokeBySubject(IssuedCredentialSubjectType subjectType, String subjectId, AuthSubject auth) {
        return dsl().update(T)
                .set(T.REVOKED_AT, Instant.now())
                .set(T.REVOKED_BY, auth.identifier())
                .where(
                        T.SUBJECT_TYPE.eq(subjectType),
                        T.SUBJECT_ID.eq(subjectId),
                        T.REVOKED_AT.isNull()
                )
                .execute();
    }

    public int revokeByScope(IssuedCredentialScope scopeType, String scopeId, AuthSubject auth) {
        return dsl().update(T)
                .set(T.REVOKED_AT, Instant.now())
                .set(T.REVOKED_BY, auth.identifier())
                .where(
                        T.SCOPE_TYPE.eq(scopeType),
                        T.SCOPE_ID.eq(scopeId),
                        T.REVOKED_AT.isNull()
                )
                .execute();
    }

    public int revokeByRotationGroup(String rotationGroup, AuthSubject auth) {
        return dsl().update(T)
                .set(T.REVOKED_AT, Instant.now())
                .set(T.REVOKED_BY, auth.identifier())
                .where(
                        T.ROTATION_GROUP.eq(rotationGroup),
                        T.REVOKED_AT.isNull()
                )
                .execute();
    }

    public List<Long> findActiveIdsBySubject(IssuedCredentialSubjectType subjectType, String subjectId) {
        return dsl().select(T.ID)
                .from(T)
                .where(
                        T.SUBJECT_TYPE.eq(subjectType),
                        T.SUBJECT_ID.eq(subjectId),
                        T.REVOKED_AT.isNull()
                )
                .fetch(T.ID);
    }

    public List<Long> findActiveIdsByScope(IssuedCredentialScope scopeType, String scopeId) {
        return dsl().select(T.ID)
                .from(T)
                .where(
                        T.SCOPE_TYPE.eq(scopeType),
                        T.SCOPE_ID.eq(scopeId),
                        T.REVOKED_AT.isNull()
                )
                .fetch(T.ID);
    }

    public List<Long> findActiveIdsByRotationGroup(String rotationGroup) {
        return dsl().select(T.ID)
                .from(T)
                .where(
                        T.ROTATION_GROUP.eq(rotationGroup),
                        T.REVOKED_AT.isNull()
                )
                .fetch(T.ID);
    }

    public boolean isActive(Long id, Instant now) {
        return dsl().fetchCount(T,
                DSL.and(
                        T.ID.eq(id),
                        T.REVOKED_AT.isNull(),
                        T.EXPIRES_AT.gt(now)
                )) > 0;
    }
}
