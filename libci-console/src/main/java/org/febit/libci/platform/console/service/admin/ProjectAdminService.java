/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service.admin;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.project.ProjectPathForm;
import org.febit.libci.platform.console.model.project.ProjectUpdateForm;
import org.febit.libci.platform.console.model.project.ProjectVisibilityForm;
import org.febit.libci.platform.console.repository.ProjectRepo;
import org.febit.libci.platform.console.service.ProjectService;
import org.febit.libci.platform.console.support.ArchivedGuard;

@Service
@lombok.RequiredArgsConstructor
public class ProjectAdminService {

    private final ProjectRepo repo;
    private final ProjectService service;
    private final ArchivedGuard guard;

    public void update(Long id, ProjectUpdateForm form) {
        repo.update(id, form);
    }

    public void patchVisibility(Long id, ProjectVisibilityForm form) {
        repo.patchVisibility(id, form.getVisibility());
    }

    public void patchPath(Long id, ProjectPathForm form) {
        repo.patchPath(id, form.getPath());
    }

    public void archive(Long id) {
        service.archive(id);
    }

    public void unarchive(Long id) {
        guard.requireProjectArchived(id);
        repo.patchArchived(id, false);
    }

    public void deleteById(Long id) {
        service.deleteById(id);
    }
}
