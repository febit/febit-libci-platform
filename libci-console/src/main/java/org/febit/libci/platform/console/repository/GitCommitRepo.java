/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.console.model.commit.GitCommitFilter;
import org.febit.libci.platform.console.repository.dao.GitCommitDao;
import org.febit.libci.platform.jmodel.po.GitCommitPO;

@Repository
@lombok.RequiredArgsConstructor
public class GitCommitRepo {

    private final GitCommitDao dao;

    public GitCommitPO require(Long id) {
        var po = dao.findById(id);
        Errors.NOT_FOUND.whenNull(po, "Git commit not found: {0}", id);
        assert po != null;
        return po;
    }

    public Page<GitCommitPO> search(Pagination page, GitCommitFilter form) {
        return dao.page(page, form);
    }
}
