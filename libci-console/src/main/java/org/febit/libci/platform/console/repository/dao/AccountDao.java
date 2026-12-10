/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.boot.auth.AuthSubject;
import org.febit.common.jooq.BaseCrudDao;
import org.jooq.Condition;
import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.common.domain.avatar.AvatarMeta;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.console.avatar.AvatarDao;
import org.febit.libci.platform.jmodel.po.AccountPO;
import org.febit.libci.platform.jmodel.record.AccountRecord;
import org.febit.libci.platform.jmodel.table.TAccount;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.febit.lang.util.Defaults.nvl;

@Repository
public class AccountDao extends BaseCrudDao<TAccount, AccountPO, Long, AccountRecord> implements AvatarDao {

    public AccountDao(Configuration conf) {
        super(conf);
    }

    public List<AccountPO> findByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return listBy(T.ID.in(ids));
    }

    @Nullable
    public AccountPO findValidByUsername(String username) {
        return findBy(
                T.USERNAME.eq(username),
                T.STATUS.eq(AccountStatus.ACTIVE),
                T.DELETED_AT.isNull()
        );
    }

    @Nullable
    public AccountPO findValidById(Long id) {
        return findBy(
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
    }

    @Nullable
    public String findDisplayNameById(Long id) {
        return findFieldBy(
                T.DISPLAY_NAME,
                T.ID.eq(id)
        );
    }

    public String findDisplayNameOrId(Long id) {
        var name = findDisplayNamesOrIds(List.of(id)).get(id);
        assert name != null;
        return name;
    }

    public Map<Long, String> findDisplayNamesOrIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        var found = new HashMap<Long, String>(ids.size());
        var rows = dsl().select(T.ID, T.DISPLAY_NAME)
                .from(T)
                .where(
                        T.ID.in(ids),
                        T.DELETED_AT.isNull()
                )
                .fetch();
        for (var row : rows) {
            found.put(row.get(T.ID), row.get(T.DISPLAY_NAME));
        }
        var result = HashMap.<Long, String>newHashMap(ids.size());
        for (var id : ids) {
            result.put(id, nvl(found.get(id), String.valueOf(id)));
        }
        return result;
    }

    public boolean existsByUsername(String username) {
        return existsBy(
                T.USERNAME.eq(username),
                T.DELETED_AT.isNull()
        );
    }

    public void updatePasswordHash(Long id, String passwordHash, AuthSubject subject) {
        update()
                .set(T.PASSWORD_HASH, passwordHash)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, subject.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int updateMfaSecret(Long id, CipherPayload secret, AuthSubject subject) {
        return update()
                .set(T.MFA_SECRET, secret)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, subject.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int enableMfa(Long id, Instant enrolledAt, AuthSubject subject) {
        return update()
                .set(T.MFA_ENABLED, true)
                .set(T.MFA_ENROLLED_AT, enrolledAt)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, subject.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int disableMfa(Long id, AuthSubject subject) {
        return update()
                .set(T.MFA_ENABLED, false)
                .set(T.MFA_SECRET, (CipherPayload) null)
                .set(T.MFA_ENROLLED_AT, (Instant) null)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, subject.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public void updateStatus(Long id, AccountStatus status, AuthSubject subject) {
        update()
                .set(T.STATUS, status)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, subject.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int replaceAvatar(Long id, AvatarMeta meta, AuthSubject subject) {
        var nextVersion = Sql.nextApplied(T.AVATAR_REVISION);
        return update()
                .set(T.AVATAR_REVISION, nextVersion)
                .set(T.AVATAR_META, meta)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, subject.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int updateAvatarMeta(Long id, AvatarMeta meta, AuthSubject subject) {
        return update()
                .set(T.AVATAR_META, meta)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, subject.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int resetAvatar(Long id, AuthSubject subject) {
        var nextVersion = Sql.nextDeleted(T.AVATAR_REVISION);
        return update()
                .set(T.AVATAR_REVISION, nextVersion)
                .set(T.AVATAR_META, (AvatarMeta) null)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, subject.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    @Nullable
    public AvatarMeta getAvatarMeta(Long id) {
        return findFieldBy(
                T.AVATAR_META,
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
    }

    public int getAvatarRevision(Long id) {
        return nvl(
                findFieldBy(
                        T.AVATAR_REVISION,
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                ),
                0
        );
    }

    public int updateDisplayName(Long id, String displayName, AuthSubject subject) {
        return update()
                .set(T.DISPLAY_NAME, displayName)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, subject.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    // TODO(#6): Soft delete keeps PII (username / display_name / password_hash) forever, failing the retention
    private int deleteBy(AuthSubject subject, Condition... conditions) {
        return dsl().update(T)
                .set(T.DELETED_BY, subject.identifier())
                .set(T.DELETED_AT, Instant.now())
                .where(conditions)
                .execute();
    }

    public int deleteById(Long id, AuthSubject subject) {
        return deleteBy(
                subject, T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
    }

    public int deleteByIds(Collection<Long> ids, AuthSubject subject) {
        if (ids.isEmpty()) {
            return 0;
        }
        return deleteBy(
                subject,
                T.ID.in(ids),
                T.DELETED_AT.isNull()
        );
    }
}
