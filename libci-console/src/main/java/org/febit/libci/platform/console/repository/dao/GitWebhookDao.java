/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.boot.auth.AuthSubject;
import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.ci.ProtectedRef;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.console.model.git.GitWebhookFilter;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;
import org.febit.libci.platform.jmodel.record.GitWebhookRecord;
import org.febit.libci.platform.jmodel.table.TGitWebhook;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

@Repository
public class GitWebhookDao
        extends BaseReadWriteDao<TGitWebhook, GitWebhookPO, Long, GitWebhookRecord> {

    public GitWebhookDao(Configuration conf) {
        super(conf);
    }

    public List<GitWebhookPO> listAscBy(GitWebhookFilter form) {
        return dsl().selectFrom(T)
                .where(form.toConditions(dsl()))
                .orderBy(T.ID.asc())
                .fetchInto(GitWebhookPO.class);
    }

    @Nullable
    @Override
    public GitWebhookPO findById(Long id) {
        return findBy(
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
    }

    @Nullable
    public Long findProjectIdById(Long id) {
        return findFieldBy(
                T.PROJECT_ID,
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
    }

    public boolean existsByRepoIdAndName(Long repoId, String name, @Nullable Long excludeId) {
        var condition = DSL.and(
                T.REPO_ID.eq(repoId),
                T.NAME.eq(name),
                T.DELETED_AT.isNull()
        );
        if (excludeId != null) {
            condition = DSL.and(condition, T.ID.ne(excludeId));
        }
        return existsBy(condition);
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

    public int updateTokenVersion(Long id) {
        return dsl().update(T)
                .set(T.TOKEN_VERSION, T.TOKEN_VERSION.add(1))
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int updateName(Long id, @Nullable String name, AuthSubject auth) {
        if (name == null) {
            return 0;
        }
        // A blank name means "no name": an empty string violates ck_git_webhook_name and holds a unique-index slot.
        String value = name.isBlank() ? null : name;
        var now = Instant.now();
        return dsl().update(T)
                .set(T.NAME, value)
                .set(T.UPDATED_AT, now)
                .set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int updateMatching(
            Long id,
            @Nullable List<GitEventKind> events,
            @Nullable List<ProtectedRef> refsInclude,
            @Nullable List<ProtectedRef> refsExclude,
            AuthSubject auth
    ) {
        var now = Instant.now();
        var step = dsl().update(T)
                .set(T.UPDATED_AT, now);
        if (events != null) {
            step.set(T.EVENTS, events);
        }
        if (refsInclude != null) {
            step.set(T.REFS_INCLUDE, refsInclude);
        }
        if (refsExclude != null) {
            step.set(T.REFS_EXCLUDE, refsExclude);
        }
        step.set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                );
        return step.execute();
    }

    public int deleteById(Long id, AuthSubject subject) {
        return dsl().update(T)
                .set(T.DELETED_BY, subject.identifier())
                .set(T.DELETED_AT, Instant.now())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int deleteByRepoId(Long repoId, AuthSubject subject) {
        return dsl().update(T)
                .set(T.DELETED_BY, subject.identifier())
                .set(T.DELETED_AT, Instant.now())
                .where(
                        T.REPO_ID.eq(repoId),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }
}
