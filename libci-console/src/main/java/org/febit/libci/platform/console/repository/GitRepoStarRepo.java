/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.console.repository.dao.GitRepoStarDao;


@Repository
@lombok.RequiredArgsConstructor
public class GitRepoStarRepo {

    private final AppAuth auth;
    private final GitRepoStarDao dao;

    @Transactional(rollbackFor = Exception.class)
    public void add(Long repoId) {
        dao.insertIfAbsent(accountId(), repoId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long repoId) {
        dao.deleteByAccountAndRepo(accountId(), repoId);
    }

    private Long accountId() {
        Errors.FORBIDDEN.whenFalse(
                auth.kind().isAccount(),
                "Unsupported subject kind: {0}", auth.kind()
        );
        return auth.sid();
    }
}
