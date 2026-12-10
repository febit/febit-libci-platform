/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service.admin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.console.model.project.ProjectPathForm;
import org.febit.libci.platform.console.model.project.ProjectUpdateForm;
import org.febit.libci.platform.console.model.project.ProjectVisibilityForm;
import org.febit.libci.platform.console.repository.ProjectRepo;
import org.febit.libci.platform.console.service.ProjectService;
import org.febit.libci.platform.console.support.ArchivedGuard;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
class ProjectAdminServiceTest {

    @Mock
    private ProjectRepo repo;
    @Mock
    private ProjectService projectService;
    @Mock
    private ArchivedGuard guard;

    @InjectMocks
    private ProjectAdminService service;

    @Test
    void updateDelegatesToRepoWithoutPublishingAudit() {
        var form = new ProjectUpdateForm();

        service.update(1L, form);

        verify(repo).update(1L, form);
        verifyNoMoreInteractions(repo);
    }

    @Test
    void deleteByIdDelegatesToServiceWithoutPublishingAudit() {
        service.deleteById(1L);

        verify(projectService).deleteById(1L);
        verifyNoMoreInteractions(projectService);
    }

    @Test
    void archiveDelegatesToService() {
        service.archive(1L);

        verify(projectService).archive(1L);
        verifyNoInteractions(repo);
    }

    @Test
    void unarchiveDelegatesToRepoPatchArchivedFalse() {
        service.unarchive(1L);

        verify(repo).patchArchived(1L, false);
        verifyNoInteractions(projectService);
    }

    @Test
    void patchVisibilityDelegatesToRepoWithFormVisibility() {
        var form = new ProjectVisibilityForm();
        form.setVisibility(Visibility.INTERNAL);

        service.patchVisibility(1L, form);

        verify(repo).patchVisibility(1L, Visibility.INTERNAL);
        verifyNoMoreInteractions(repo);
    }

    @Test
    void patchPathDelegatesToRepoWithFormPath() {
        var form = new ProjectPathForm();
        form.setPath("renamed");

        service.patchPath(1L, form);

        verify(repo).patchPath(1L, "renamed");
        verifyNoMoreInteractions(repo);
    }
}
