/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.aware.ProjectStarAware;
import org.febit.libci.platform.console.repository.dao.ProjectStarDao;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

@Service
@lombok.RequiredArgsConstructor
public class ProjectStarAssembler {

    private final ProjectAuthing authing;
    private final ProjectStarDao dao;

    public void fill(@Nullable ProjectStarAware aware) {
        if (aware == null) {
            return;
        }
        fillAll(Set.of(aware));
    }

    public void fillAll(@Nullable Collection<? extends ProjectStarAware> collection) {
        if (collection == null || collection.isEmpty()) {
            return;
        }
        var accountId = authing.accountId();
        var projectIds = new LinkedHashSet<Long>();
        for (var aware : collection) {
            var id = aware.getProjectId();
            if (id != null) {
                projectIds.add(id);
            }
        }
        if (projectIds.isEmpty()) {
            return;
        }
        var starIds = Set.copyOf(
                dao.listProjectIdsByAccount(accountId)
        );
        for (var aware : collection) {
            var id = aware.getProjectId();
            aware.setStarred(id != null && starIds.contains(id));
        }
    }
}
