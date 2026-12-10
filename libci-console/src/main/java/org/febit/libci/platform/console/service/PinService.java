/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.access.GitRepoAccess;
import org.febit.libci.platform.common.domain.access.ProjectAccess;
import org.febit.libci.platform.common.domain.pin.PinScene;
import org.febit.libci.platform.common.domain.pin.PinTargetType;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.repository.PinRepo;

import java.util.LinkedHashSet;
import java.util.List;

@Service
@lombok.RequiredArgsConstructor
public class PinService {

    // Must match the frontend PIN_LIMIT.
    public static final int MAX_PROJECT_PIN_SIZE = 9;

    // Must match the frontend PROJECT_GIT_REPO_PIN_LIMIT.
    public static final int MAX_PROJECT_GIT_REPO_PIN_SIZE = 12;

    private final PinRepo repo;
    private final ProjectAuthing authing;

    public void putProjectIds(String scene, List<Long> projectIds) {
        var distinctIds = new LinkedHashSet<>(projectIds);
        requireWithinLimit(distinctIds.size(), MAX_PROJECT_PIN_SIZE);
        for (var id : distinctIds) {
            authing.project().ensure(ProjectAccess.VIEW, id);
        }
        repo.put(PinTargetType.PROJECT, scene, distinctIds);
    }

    public void putProjectGitRepoIds(long projectId, List<Long> gitRepoIds) {
        var distinctIds = new LinkedHashSet<>(gitRepoIds);
        requireWithinLimit(distinctIds.size(), MAX_PROJECT_GIT_REPO_PIN_SIZE);
        authing.project().ensure(ProjectAccess.VIEW, projectId);

        repo.requireGitReposInProject(projectId, distinctIds);
        for (var id : distinctIds) {
            authing.gitRepos().ensure(GitRepoAccess.VIEW, id);
        }
        repo.put(PinTargetType.GIT_REPO, PinScene.projectGitReposKey(projectId), distinctIds);
    }

    private static void requireWithinLimit(int size, int maxSize) {
        Errors.BAD_REQUEST.whenFalse(size <= maxSize, "Pin targets exceed limit {0}: {1}", maxSize, size);
    }
}
