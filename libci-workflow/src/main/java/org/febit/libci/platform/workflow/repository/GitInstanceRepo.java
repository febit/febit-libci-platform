/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.jmodel.po.GitInstancePO;
import org.febit.libci.platform.workflow.repository.dao.GitInstanceDao;


@Repository
@lombok.RequiredArgsConstructor
public class GitInstanceRepo {

    private final GitInstanceDao dao;

    public GitInstancePO require(Long id) {
        var po = dao.findById(id);
        Errors.NOT_FOUND.whenNull(po, "Git-instance not found: {0}", id);
        assert po != null;
        return po;
    }
}
