/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.aware.GitRepoStarAware;
import org.febit.libci.platform.console.repository.dao.GitRepoStarDao;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

@Service
@lombok.RequiredArgsConstructor
public class GitRepoStarAssembler {

    private final ProjectAuthing authing;
    private final GitRepoStarDao dao;

    public void fill(@Nullable GitRepoStarAware aware) {
        if (aware == null) {
            return;
        }
        fillAll(Set.of(aware));
    }

    public void fillAll(@Nullable Collection<? extends GitRepoStarAware> collection) {
        if (collection == null || collection.isEmpty()) {
            return;
        }
        var accountId = authing.accountId();
        var repoIds = new LinkedHashSet<Long>();
        for (var aware : collection) {
            var id = aware.getGitRepoId();
            if (id != null) {
                repoIds.add(id);
            }
        }
        if (repoIds.isEmpty()) {
            return;
        }
        var starIds = Set.copyOf(
                dao.listGitRepoIdsByAccount(accountId)
        );
        for (var aware : collection) {
            var id = aware.getGitRepoId();
            aware.setStarred(id != null && starIds.contains(id));
        }
    }
}
