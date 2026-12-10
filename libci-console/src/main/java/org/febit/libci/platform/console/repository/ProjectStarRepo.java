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
import org.febit.libci.platform.console.repository.dao.ProjectStarDao;

@Repository
@lombok.RequiredArgsConstructor
public class ProjectStarRepo {

    private final AppAuth auth;
    private final ProjectStarDao dao;

    @Transactional(rollbackFor = Exception.class)
    public void add(Long projectId) {
        dao.insertIfAbsent(accountId(), projectId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long projectId) {
        dao.deleteByAccountAndProject(accountId(), projectId);
    }

    private Long accountId() {
        Errors.FORBIDDEN.whenFalse(
                auth.kind().isAccount(),
                "Unsupported subject kind: {0}", auth.kind()
        );
        return auth.sid();
    }
}
