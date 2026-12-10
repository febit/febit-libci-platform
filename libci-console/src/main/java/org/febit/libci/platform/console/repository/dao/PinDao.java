/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.common.jooq.IDeleteDao;
import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.pin.PinTargetType;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.PinPO;
import org.febit.libci.platform.jmodel.record.PinRecord;
import org.febit.libci.platform.jmodel.table.TGitRepo;
import org.febit.libci.platform.jmodel.table.TPin;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Repository
public class PinDao extends BaseReadWriteDao<TPin, PinPO, Long, PinRecord>
        implements IDeleteDao<TPin, PinPO, Long, PinRecord> {

    public PinDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    public Object findTargetsByAccountTypeScene(Long accountId, PinTargetType targetType, String scene) {
        return findFieldBy(
                T.TARGETS,
                T.ACCOUNT_ID.eq(accountId),
                T.TARGET_TYPE.eq(targetType),
                T.SCENE.eq(scene)
        );
    }

    public List<Long> findGitRepoIdsByProject(Long projectId, Collection<Long> gitRepoIds) {
        if (gitRepoIds.isEmpty()) {
            return List.of();
        }
        var repo = TGitRepo.GIT_REPO;
        return dsl().select(repo.ID)
                .from(repo)
                .where(DSL.and(
                        repo.PROJECT_ID.eq(projectId),
                        repo.ID.in(gitRepoIds),
                        repo.DELETED_AT.isNull()
                ))
                .fetch(repo.ID);
    }

    public void upsertTargets(Long accountId, PinTargetType targetType, String scene, Object targets) {
        var now = Instant.now();
        dsl().insertInto(T,
                        T.ACCOUNT_ID,
                        T.TARGET_TYPE,
                        T.SCENE,
                        T.TARGETS,
                        T.CREATED_AT,
                        T.UPDATED_AT
                )
                .values(
                        accountId,
                        targetType,
                        scene,
                        targets,
                        now,
                        now
                )
                .onConflict(T.ACCOUNT_ID, T.TARGET_TYPE, T.SCENE)
                .doUpdate()
                .set(T.TARGETS, targets)
                .set(T.UPDATED_AT, now)
                .execute();
    }

    public void deleteByAccountTypeScene(Long accountId, PinTargetType targetType, String scene) {
        deleteBy(
                T.ACCOUNT_ID.eq(accountId),
                T.TARGET_TYPE.eq(targetType),
                T.SCENE.eq(scene)
        );
    }
}
