/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.support;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.ProjectRepo;

import org.jspecify.annotations.Nullable;

@Component
@lombok.RequiredArgsConstructor
public class ArchivedGuard {

    private final ProjectRepo projectRepo;
    private final GitRepoRepo gitRepoRepo;

    public void requireProjectActive(@Nullable Long projectId) {
        projectRepo.requireNotArchived(projectId);
    }

    public void requireRepoActive(@Nullable Long repoId) {
        gitRepoRepo.requireNotArchived(repoId);
    }

    public void requireProjectArchived(@Nullable Long projectId) {
        projectRepo.requireArchived(projectId);
    }
}
