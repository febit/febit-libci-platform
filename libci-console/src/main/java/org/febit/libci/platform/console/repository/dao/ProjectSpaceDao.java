/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.boot.auth.AuthSubject;
import org.jooq.Condition;
import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.domain.avatar.AvatarMeta;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.console.avatar.AvatarDao;
import org.febit.libci.platform.jmodel.po.ProjectSpacePO;
import org.febit.libci.platform.jmodel.record.ProjectSpaceRecord;
import org.febit.libci.platform.jmodel.table.TProjectSpace;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import static org.febit.lang.util.Defaults.nvl;

@Repository
public class ProjectSpaceDao extends BaseReadWriteDao<TProjectSpace, ProjectSpacePO, Long, ProjectSpaceRecord> implements AvatarDao {

    public ProjectSpaceDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    public ProjectSpacePO findById(Long id) {
        return findBy(
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
    }

    public List<ProjectSpacePO> listByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.ID.in(ids),
                T.DELETED_AT.isNull()
        );
    }

    public List<ProjectSpacePO> listByParentIds(Collection<Long> parentIds) {
        if (parentIds.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.PARENT_ID.in(parentIds),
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
    public ProjectSpacePO findByFullPath(String fullPath) {
        return findBy(
                T.FULL_PATH.eq(fullPath),
                T.DELETED_AT.isNull()
        );
    }

    public List<ProjectSpacePO> listActive() {
        return listBy(T.DELETED_AT.isNull());
    }

    /**
     * Matches {@code full_path} equals or starts with {@code fullPath + "/"} only: a bare prefix would also match
     * {@code /ab} for {@code /a}.
     */
    public List<Long> listSubtreeIds(String fullPath) {
        return dsl().select(T.ID)
                .from(T)
                .where(DSL.and(
                        T.DELETED_AT.isNull(),
                        DSL.or(
                                T.FULL_PATH.eq(fullPath),
                                T.FULL_PATH.startsWith(fullPath + "/")
                        )
                ))
                .fetch(T.ID);
    }

    public boolean existsByParentIdAndPath(Long parentId, String path, @Nullable Long excludeId) {
        var condition = DSL.and(
                T.PARENT_ID.eq(parentId),
                T.PATH.eq(path),
                T.DELETED_AT.isNull()
        );
        if (excludeId != null) {
            condition = DSL.and(condition, T.ID.ne(excludeId));
        }
        return existsBy(condition);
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

    public int updateBase(Long id, @Nullable String name, @Nullable String description, AuthSubject auth) {
        var now = Instant.now();
        var step = dsl().update(T)
                .set(T.UPDATED_AT, now);
        if (name != null) {
            step.set(T.NAME, name);
        }
        if (description != null) {
            step.set(T.DESCRIPTION, description);
        }
        step.set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                );
        return step.execute();
    }

    public int updatePath(Long id, String path, AuthSubject auth) {
        var now = Instant.now();
        return dsl().update(T)
                .set(T.PATH, path)
                .set(T.UPDATED_AT, now)
                .set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int updateParentId(Long id, Long parentId, AuthSubject auth) {
        var now = Instant.now();
        return dsl().update(T)
                .set(T.PARENT_ID, parentId)
                .set(T.UPDATED_AT, now)
                .set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int updateParentIds(Long id, Long[] parentIds, AuthSubject auth) {
        var now = Instant.now();
        return dsl().update(T)
                .set(T.PARENT_IDS, parentIds)
                .set(T.UPDATED_AT, now)
                .set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int updateStructure(Long id, String fullPath, Long[] parentIds, AuthSubject auth) {
        var now = Instant.now();
        return dsl().update(T)
                .set(T.FULL_PATH, fullPath)
                .set(T.PARENT_IDS, parentIds)
                .set(T.UPDATED_AT, now)
                .set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int updateVisibility(Long id, Visibility visibility, AuthSubject auth) {
        var now = Instant.now();
        return dsl().update(T)
                .set(T.VISIBILITY, visibility)
                .set(T.UPDATED_AT, now)
                .set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int replaceAvatar(Long id, AvatarMeta meta, AuthSubject auth) {
        var now = Instant.now();
        var nextVersion = Sql.nextApplied(T.AVATAR_REVISION);
        return dsl().update(T)
                .set(T.AVATAR_REVISION, nextVersion)
                .set(T.AVATAR_META, meta)
                .set(T.UPDATED_AT, now)
                .set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int updateAvatarMeta(Long id, AvatarMeta meta, AuthSubject auth) {
        var now = Instant.now();
        return dsl().update(T)
                .set(T.AVATAR_META, meta)
                .set(T.UPDATED_AT, now)
                .set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }

    public int resetAvatar(Long id, AuthSubject auth) {
        var now = Instant.now();
        var nextVersion = Sql.nextDeleted(T.AVATAR_REVISION);
        return dsl().update(T)
                .set(T.AVATAR_REVISION, nextVersion)
                .set(T.AVATAR_META, (AvatarMeta) null)
                .set(T.UPDATED_AT, now)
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
