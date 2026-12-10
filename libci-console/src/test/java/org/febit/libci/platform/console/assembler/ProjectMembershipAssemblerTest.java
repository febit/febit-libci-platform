/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.access.ProjectRole;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.aware.ProjectMembershipAware;
import org.febit.libci.platform.console.model.project.ProjectMembershipVO;
import org.febit.libci.platform.console.repository.dao.ProjectMemberDao;
import org.febit.libci.platform.jmodel.po.ProjectMemberPO;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectMembershipAssemblerTest {

    @Mock
    private ProjectAuthing authing;
    @Mock
    private ProjectMemberDao dao;

    @InjectMocks
    private ProjectMembershipAssembler assembler;

    private static ProjectMemberPO member(long projectId, ProjectRole... roles) {
        var po = new ProjectMemberPO();
        po.setProjectId(projectId);
        po.setRoles(List.of(roles));
        return po;
    }

    @Test
    void fillNullAwareIsNoOp() {
        assembler.fill(null);

        verifyNoInteractions(dao, authing);
    }

    @Test
    void fillAllIgnoresNullOrEmptyCollection() {
        assembler.fillAll(null);
        assembler.fillAll(List.of());

        verifyNoInteractions(dao, authing);
    }

    @Test
    void fillAllSkipsLookupWhenNoProjectId() {
        var aware = new TestAware(null);

        assembler.fillAll(List.of(aware));

        verifyNoInteractions(dao);
        assertNull(aware.membership);
    }

    @Test
    void fillResolvesRolesOfCurrentAccount() {
        when(authing.accountId()).thenReturn(7L);
        when(authing.isAdmin()).thenReturn(false);
        when(dao.listByProjectsAndAccount(Set.of(11L), 7L))
                .thenReturn(List.of(member(11L, ProjectRole.MAINTAINER)));
        var aware = new TestAware(11L);

        assembler.fill(aware);

        assertNotNull(aware.membership);
        assertEquals(11L, aware.membership.getProjectId());
        assertFalse(aware.membership.isAdmin());
        assertThat(aware.membership.getRoles()).containsExactly(ProjectRole.MAINTAINER);
        assertThat(aware.membership.getAccesses()).isNotEmpty();
    }

    @Test
    void fillMergesRolesOfSameProjectAcrossRows() {
        when(authing.accountId()).thenReturn(7L);
        when(dao.listByProjectsAndAccount(Set.of(11L), 7L))
                .thenReturn(List.of(
                        member(11L, ProjectRole.DEVELOPER),
                        member(11L, ProjectRole.VIEWER)));
        var aware = new TestAware(11L);

        assembler.fill(aware);

        assertThat(aware.membership.getRoles())
                .containsExactly(ProjectRole.DEVELOPER, ProjectRole.VIEWER);
    }

    @Test
    void fillMarksAdminAndGrantsEveryAccess() {
        when(authing.accountId()).thenReturn(7L);
        when(authing.isAdmin()).thenReturn(true);
        when(dao.listByProjectsAndAccount(Set.of(11L), 7L)).thenReturn(List.of());
        var aware = new TestAware(11L);

        assembler.fill(aware);

        assertTrue(aware.membership.isAdmin());
        assertThat(aware.membership.getRoles()).isEmpty();
        assertThat(aware.membership.getAccesses()).isNotEmpty();
    }

    @Test
    void fillLeavesEmptyRolesWhenNoMembershipRow() {
        when(authing.accountId()).thenReturn(7L);
        when(dao.listByProjectsAndAccount(Set.of(11L), 7L)).thenReturn(List.of());
        var aware = new TestAware(11L);

        assembler.fill(aware);

        assertThat(aware.membership.getRoles()).isEmpty();
        assertThat(aware.membership.getAccesses()).isEmpty();
    }

    @Test
    void fillAllResolvesEveryProjectInSingleQuery() {
        when(authing.accountId()).thenReturn(7L);
        when(dao.listByProjectsAndAccount(Set.of(11L, 12L), 7L))
                .thenReturn(List.of(member(12L, ProjectRole.OWNER)));
        var withRole = new TestAware(12L);
        var withoutRow = new TestAware(11L);
        var duplicate = new TestAware(12L);

        assembler.fillAll(List.of(withRole, withoutRow, duplicate));

        assertThat(withRole.membership.getRoles()).containsExactly(ProjectRole.OWNER);
        assertThat(duplicate.membership.getRoles()).containsExactly(ProjectRole.OWNER);
        assertThat(withoutRow.membership.getRoles()).isEmpty();
    }

    @Test
    void listByProjectsKeepsRequestedOrderAndFillsGaps() {
        when(authing.accountId()).thenReturn(7L);
        when(authing.isAdmin()).thenReturn(false);
        when(dao.listByProjectsAndAccount(Set.of(11L, 12L), 7L))
                .thenReturn(List.of(member(11L, ProjectRole.DEVELOPER)));

        var result = assembler.listByProjects(List.of(11L, 12L));

        assertThat(result).hasSize(2);
        assertEquals(11L, result.get(0).getProjectId());
        assertThat(result.get(0).getRoles()).containsExactly(ProjectRole.DEVELOPER);
        assertEquals(12L, result.get(1).getProjectId());
        assertThat(result.get(1).getRoles()).isEmpty();
    }

    static class TestAware implements ProjectMembershipAware {

        private final Long projectId;

        private ProjectMembershipVO membership;

        TestAware(Long projectId) {
            this.projectId = projectId;
        }

        @Override
        public Long getProjectId() {
            return projectId;
        }

        @Override
        public void setMembership(ProjectMembershipVO membership) {
            this.membership = membership;
        }
    }
}
