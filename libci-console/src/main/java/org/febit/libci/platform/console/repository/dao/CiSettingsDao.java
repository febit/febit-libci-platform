/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.CiSettingsPO;
import org.febit.libci.platform.jmodel.record.CiSettingsRecord;
import org.febit.libci.platform.jmodel.table.TCiSettings;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static org.febit.lang.util.Defaults.nvl;

@Repository
public class CiSettingsDao extends BaseReadWriteDao<TCiSettings, CiSettingsPO, Long, CiSettingsRecord> {

    public CiSettingsDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    public CiSettingsPO findByRepoKey(Long repoId, CiOption key) {
        return findBy(
                T.GIT_REPO_ID.eq(repoId),
                T.KEY.eq(key)
        );
    }

    @Nullable
    public Object findValueByRepoKey(Long repoId, CiOption key) {
        return findFieldBy(
                T.VALUE,
                T.GIT_REPO_ID.eq(repoId),
                T.KEY.eq(key)
        );
    }

    public int deleteByRepoKey(Long repoId, CiOption key) {
        return dsl()
                .deleteFrom(T)
                .where(
                        T.GIT_REPO_ID.eq(repoId),
                        T.KEY.eq(key)
                )
                .execute();
    }

    public void upsert(CiSettingsPO po, AppAuth operator) {
        var now = Instant.now();
        var auth = operator.identifier();
        dsl().insertInto(T,
                        T.PROJECT_ID,
                        T.GIT_REPO_ID,
                        T.KEY,
                        T.VALUE,
                        T.CREATED_AT,
                        T.CREATED_BY,
                        T.UPDATED_AT,
                        T.UPDATED_BY
                )
                .values(
                        po.getProjectId(),
                        po.getGitRepoId(),
                        po.getKey(),
                        po.getValue(),
                        nvl(po.getCreatedAt(), now),
                        nvl(po.getCreatedBy(), auth),
                        nvl(po.getUpdatedAt(), now),
                        nvl(po.getUpdatedBy(), auth)
                )
                .onConflict(T.GIT_REPO_ID, T.KEY)
                .doUpdate()
                .set(T.VALUE, po.getValue())
                .set(T.UPDATED_AT, now)
                .set(T.UPDATED_BY, auth)
                .execute();
    }
}
