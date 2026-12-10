/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.springframework.stereotype.Repository;

import org.febit.libci.platform.console.model.ref.GitRefFilter;
import org.febit.libci.platform.console.repository.dao.GitRefDao;
import org.febit.libci.platform.jmodel.po.GitRefPO;

import org.jspecify.annotations.Nullable;

import java.util.List;

@Repository
@lombok.RequiredArgsConstructor
public class GitRefRepo {

    private final GitRefDao dao;

    public List<GitRefPO> list(@Nullable GitRefFilter form, int limit) {
        if (form == null) {
            form = new GitRefFilter();
        }
        return dao.listBy(form, limit);
    }
}
