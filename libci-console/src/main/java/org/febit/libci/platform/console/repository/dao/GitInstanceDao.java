/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.boot.auth.AuthSubject;
import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.git.GitInstanceAdminCredential;
import org.febit.libci.platform.common.domain.git.GitInstanceOauthCredential;
import org.febit.libci.platform.common.domain.git.GitInstanceQuickLinkConfig;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.GitInstancePO;
import org.febit.libci.platform.jmodel.record.GitInstanceRecord;
import org.febit.libci.platform.jmodel.table.TGitInstance;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Repository
public class GitInstanceDao extends BaseReadWriteDao<TGitInstance, GitInstancePO, Long, GitInstanceRecord> {

    public GitInstanceDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    @Override
    public GitInstancePO findById(Long id) {
        return findBy(
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
    }

    public List<GitInstancePO> listByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.ID.in(ids),
                T.DELETED_AT.isNull()
        );
    }

    public boolean existsBySlug(String slug) {
        return existsBy(
                T.SLUG.eq(slug),
                T.DELETED_AT.isNull()
        );
    }

    public boolean updateBasics(GitInstancePO po, AuthSubject auth) {
        return dsl().update(T)
                .set(T.NAME, po.getName())
                .set(T.DESCRIPTION, po.getDescription())
                .set(T.BASE_URLS, po.getBaseUrls())
                .set(T.CMDB_UID, po.getCmdbUid())
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, auth.identifier())
                .where(T.DELETED_AT.isNull(), T.ID.eq(po.getId()))
                .execute() > 0;
    }

    public boolean updateAdminCredential(Long id, @Nullable GitInstanceAdminCredential credential, AuthSubject auth) {
        return dsl().update(T)
                .set(T.ADMIN_CREDENTIAL, credential)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, auth.identifier())
                .where(T.DELETED_AT.isNull(), T.ID.eq(id))
                .execute() > 0;
    }

    public boolean updateOauthCredential(Long id, @Nullable GitInstanceOauthCredential credential, AuthSubject auth) {
        return dsl().update(T)
                .set(T.OAUTH_CREDENTIAL, credential)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, auth.identifier())
                .where(T.DELETED_AT.isNull(), T.ID.eq(id))
                .execute() > 0;
    }

    public boolean updateQuickLinkConfig(Long id, GitInstanceQuickLinkConfig config, AuthSubject auth) {
        return dsl().update(T)
                .set(T.QUICK_LINK_CONFIG, config)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, auth.identifier())
                .where(T.DELETED_AT.isNull(), T.ID.eq(id))
                .execute() > 0;
    }

    public boolean updateQuickLinkEnabled(Long id, boolean enabled, AuthSubject auth) {
        return dsl().update(T)
                .set(T.QUICK_LINK_ENABLED, enabled)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, auth.identifier())
                .where(T.DELETED_AT.isNull(), T.ID.eq(id))
                .execute() > 0;
    }

    public boolean updateEnabled(Long id, boolean enabled, AuthSubject auth) {
        var now = Instant.now();
        return dsl().update(T)
                .set(T.ENABLED, enabled)
                .set(T.UPDATED_AT, now)
                .set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.DELETED_AT.isNull(),
                        T.ID.eq(id)
                )
                .execute() > 0;
    }
}
