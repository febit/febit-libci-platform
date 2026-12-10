/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.domain.git.GitRefKind;
import org.febit.libci.platform.jmodel.po.GitRefPO;
import org.febit.libci.platform.webhook.repository.dao.GitRefDao;


@Repository
@lombok.RequiredArgsConstructor
public class GitRefRepo {

    private final GitRefDao dao;

    @Transactional(rollbackFor = Exception.class)
    public void upsert(GitRefPO po) {
        dao.upsert(po);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteRef(Long repoId, GitRefKind kind, String name) {
        dao.deleteRef(repoId, kind, name);
    }

}
