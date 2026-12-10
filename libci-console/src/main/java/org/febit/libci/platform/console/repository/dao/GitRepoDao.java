/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.boot.auth.AuthSubject;
import org.jooq.Condition;
import org.jooq.Configuration;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.common.PasswordCredential;
import org.febit.libci.platform.common.domain.common.SshKeyCredential;
import org.febit.libci.platform.common.domain.git.GitRepoSourceAttrs;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.record.GitRepoRecord;
import org.febit.libci.platform.jmodel.table.TGitRepo;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Repository
public class GitRepoDao extends BaseReadWriteDao<TGitRepo, GitRepoPO, Long, GitRepoRecord> {

    public GitRepoDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    @Override
    public GitRepoPO findById(Long id) {
        return findActiveById(id);
    }

    @Nullable
    public GitRepoPO findActiveById(Long id) {
        return findBy(
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
    }

    public List<GitRepoPO> listByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.ID.in(ids),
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

    @Nullable
    public String findNameById(Long id) {
        return findFieldBy(
                T.NAME,
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
    }

    @Nullable
    public String findPathById(Long id) {
        return findFieldBy(
                T.PATH,
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
    }

    /**
     * Mirrors unique index {@code uk_git_repo_instance_id_path}: path is unique per instance, not per project.
     */
    public boolean existsByInstanceIdAndPath(Long instanceId, String path, @Nullable Long excludeId) {
        var condition = DSL.and(
                T.INSTANCE_ID.eq(instanceId),
                T.PATH.eq(path),
                T.DELETED_AT.isNull()
        );
        if (excludeId != null) {
            condition = DSL.and(condition, T.ID.ne(excludeId));
        }
        return existsBy(condition);
    }

    public int updateBasic(
            Long id,
            @Nullable String name,
            @Nullable String path,
            @Nullable String description,
            @Nullable String cmdbUid,
            AuthSubject auth
    ) {
        var now = Instant.now();
        var step = dsl().update(T)
                .set(T.UPDATED_AT, now);
        if (name != null) {
            step.set(T.NAME, name);
        }
        if (path != null) {
            step.set(T.PATH, path);
        }
        if (description != null) {
            step.set(T.DESCRIPTION, description);
        }
        if (cmdbUid != null) {
            step.set(T.CMDB_UID, cmdbUid);
        }
        step.set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                );
        return step.execute();
    }

    public int updateCloneUrls(
            Long id,
            @Nullable String urlSsh,
            @Nullable String urlHttp,
            @Nullable String urlHttps,
            AuthSubject auth
    ) {
        // Replace semantics (PUT /urls): the form carries the full url config, an absent value means
        // "cleared" and must null the column, not leave the previous one in place.
        return dsl().update(T)
                .set(T.URL_SSH, urlSsh)
                .set(T.URL_HTTP, urlHttp)
                .set(T.URL_HTTPS, urlHttps)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int updateSourceAttrs(Long id, GitRepoSourceAttrs attrs, AuthSubject auth) {
        var now = Instant.now();
        return dsl().update(T)
                .set(T.SOURCE_ATTRS, attrs)
                .set(T.UPDATED_AT, now)
                .set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int updateArchived(Long id, boolean archived, AuthSubject auth) {
        var now = Instant.now();
        return dsl().update(T)
                .set(T.ARCHIVED, archived)
                .set(T.ARCHIVED_AT, archived ? now : null)
                .set(T.ARCHIVED_BY, archived ? auth.identifier() : null)
                .set(T.UPDATED_AT, now)
                .set(T.UPDATED_BY, auth.identifier())
                .where(DSL.and(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull(),
                        archived ? T.ARCHIVED.isFalse() : T.ARCHIVED.isTrue()
                ))
                .execute();
    }

    public int updateSshCredential(
            Long id,
            @Nullable SshKeyCredential ssh,
            AuthSubject auth
    ) {
        return updateCredentialColumn(T.SSH_KEY_CREDENTIAL, ssh, id, auth);
    }

    public int updatePasswordCredential(
            Long id,
            @Nullable PasswordCredential password,
            AuthSubject auth
    ) {
        return updateCredentialColumn(T.PASSWORD_CREDENTIAL, password, id, auth);
    }

    private <V> int updateCredentialColumn(
            Field<V> field,
            @Nullable V value,
            Long id,
            AuthSubject auth
    ) {
        return dsl().update(T)
                .set(field, value)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    private int deleteBy(AuthSubject subject, Condition... conditions) {
        return dsl().update(T)
                .set(T.DELETED_BY, subject.identifier())
                .set(T.DELETED_AT, Instant.now())
                .where(conditions)
                .execute();
    }

    public int deleteById(Long id, AuthSubject subject) {
        return deleteBy(
                subject,
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
    }

}
