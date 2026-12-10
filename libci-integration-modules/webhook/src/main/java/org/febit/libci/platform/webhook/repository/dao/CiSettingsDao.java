/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.jmodel.po.CiSettingsPO;
import org.febit.libci.platform.jmodel.record.CiSettingsRecord;
import org.febit.libci.platform.jmodel.table.TCiSettings;

import org.jspecify.annotations.Nullable;


@Repository
public class CiSettingsDao extends BaseQueryDao<TCiSettings, CiSettingsPO, Long, CiSettingsRecord> {

    public CiSettingsDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    public Object findValueByRepoKey(Long repoId, CiOption key) {
        return findFieldBy(
                T.VALUE,
                T.GIT_REPO_ID.eq(repoId),
                T.KEY.eq(key)
        );
    }
}
