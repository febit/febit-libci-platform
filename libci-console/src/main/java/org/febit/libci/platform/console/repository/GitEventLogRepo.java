/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.springframework.stereotype.Repository;

import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.git.GitEventLogFilter;
import org.febit.libci.platform.console.repository.dao.GitEventLogDao;
import org.febit.libci.platform.jmodel.po.GitEventLogPO;

import java.util.UUID;

@Repository
@lombok.RequiredArgsConstructor
public class GitEventLogRepo {

    private final GitEventLogDao dao;

    public KeysetPage<GitEventLogPO, UUID> search(int size, GitEventLogFilter form) {
        return KeysetPage.of(dao.keyset(size, form), size, GitEventLogPO::getId);
    }
}
