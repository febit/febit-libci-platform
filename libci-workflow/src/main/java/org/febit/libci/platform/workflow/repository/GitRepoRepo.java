/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.workflow.repository.dao.GitRepoDao;

import org.jspecify.annotations.Nullable;


@Repository
@lombok.RequiredArgsConstructor
public class GitRepoRepo {

    private final GitRepoDao dao;

    @Nullable
    public GitRepoPO find(Long id) {
        return dao.findById(id);
    }

    public GitRepoPO require(Long id) {
        var po = dao.findById(id);
        Errors.NOT_FOUND.whenNull(po, "Git-repo not found: {0}", id);
        assert po != null;
        return po;
    }
}
