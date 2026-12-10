/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceCreateForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMemberPatchForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMoveForm;
import org.febit.libci.platform.console.repository.ProjectRepo;
import org.febit.libci.platform.console.repository.ProjectSpaceMemberRepo;
import org.febit.libci.platform.console.repository.ProjectSpaceRepo;
import org.febit.libci.platform.jmodel.po.ProjectSpacePO;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectSpaceServiceTest {

    private static final long SPACE_ID = 11L;
    private static final long SELF_ID = 7L;

    @Mock
    private AppAuth auth;
    @Mock
    private ProjectSpaceRepo repo;
    @Mock
    private ProjectSpaceMemberRepo memberRepo;
    @Mock
    private ProjectRepo projectRepo;

    @InjectMocks
    private ProjectSpaceService service;

    private static ProjectSpaceCreateForm form(@Nullable Boolean ownerSelf, @Nullable List<Long> owners) {
        var form = new ProjectSpaceCreateForm();
        form.setOwnerSelf(ownerSelf);
        form.setOwners(owners);
        return form;
    }

    private ProjectSpaceMemberPatchForm capturedMembers() {
        var captor = ArgumentCaptor.forClass(ProjectSpaceMemberPatchForm.class);
        verify(memberRepo).add(eq(SPACE_ID), captor.capture());
        return captor.getValue();
    }

    private void givenCreatedSpace() {
        var po = new ProjectSpacePO();
        po.setId(SPACE_ID);
        when(repo.create(any())).thenReturn(po);
    }

    @Test
    void create_addsSelfAsOwnerByDefault() {
        givenCreatedSpace();
        when(auth.sid()).thenReturn(SELF_ID);

        assertEquals(SPACE_ID, service.create(form(null, List.of(9L))).getId());

        var members = capturedMembers();
        assertEquals(Set.of(SELF_ID, 9L), Set.copyOf(members.getAccountIds()));
        assertEquals(ProjectSpaceRole.OWNER, members.getRole());
        assertEquals(Boolean.TRUE, members.getExactly());
    }

    @Test
    void create_skipsSelfWhenDisabled() {
        givenCreatedSpace();

        service.create(form(false, List.of(9L)));

        assertEquals(List.of(9L), List.copyOf(capturedMembers().getAccountIds()));
        verify(auth, never()).sid();
    }

    @Test
    void create_addsNoMemberWhenNoOwnersRequested() {
        givenCreatedSpace();

        service.create(form(false, null));

        verify(memberRepo, never()).add(anyLong(), any());
    }

    @Test
    void create_deduplicatesOwners() {
        givenCreatedSpace();
        when(auth.sid()).thenReturn(SELF_ID);

        service.create(form(true, List.of(SELF_ID, 9L, 9L)));

        assertThat(capturedMembers().getAccountIds()).hasSize(2);
    }

    private static ProjectSpacePO space(long id) {
        var po = new ProjectSpacePO();
        po.setId(id);
        return po;
    }

    @Test
    void patchPath_recomputesFullPathsOfAffectedProjects() {
        var affected = List.of(space(31L), space(32L));
        when(repo.listSubtree(SPACE_ID)).thenReturn(affected);

        service.patchPath(SPACE_ID, "acme/platform");

        verify(repo).patchPath(SPACE_ID, "acme/platform");
        verify(repo).listSubtree(SPACE_ID);
        verify(projectRepo).recomputeFullPaths(affected);
    }

    @Test
    void move_recomputesFullPathsAndSyncsRootSpacesOfAffectedProjects() {
        var form = new ProjectSpaceMoveForm();
        var affected = List.of(space(31L));
        when(repo.listSubtree(SPACE_ID)).thenReturn(affected);

        service.move(SPACE_ID, form);

        verify(repo).move(SPACE_ID, form);
        verify(repo).listSubtree(SPACE_ID);
        verify(projectRepo).recomputeFullPaths(affected);
        verify(projectRepo).syncRootSpaceIds(affected);
    }

    @Test
    void patchPath_propagatesEmptyAffectedList() {
        when(repo.listSubtree(SPACE_ID)).thenReturn(List.of());

        service.patchPath(SPACE_ID, "acme");

        verify(projectRepo).recomputeFullPaths(List.<ProjectSpacePO>of());
    }
}
