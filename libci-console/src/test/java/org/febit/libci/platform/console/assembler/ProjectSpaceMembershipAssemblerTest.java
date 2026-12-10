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

import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.console.auth.ProjectSpaceAuthing;
import org.febit.libci.platform.console.model.aware.SpaceMembershipAware;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMembershipVO;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceMemberDao;
import org.febit.libci.platform.jmodel.po.ProjectSpaceMemberPO;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectSpaceMembershipAssemblerTest {

    @Mock
    private ProjectSpaceAuthing authing;
    @Mock
    private ProjectSpaceMemberDao dao;

    @InjectMocks
    private ProjectSpaceMembershipAssembler assembler;

    private static ProjectSpaceMemberPO member(long spaceId, ProjectSpaceRole role) {
        var po = new ProjectSpaceMemberPO();
        po.setSpaceId(spaceId);
        po.setRole(role.name());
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
    void fillAllWithoutSpaceIdBuildsMembershipWithoutRole() {
        when(dao.listBySpacesAndAccount(Set.of(), 7L)).thenReturn(List.of());
        when(authing.accountId()).thenReturn(7L);
        var aware = new TestAware(null);

        assembler.fillAll(List.of(aware));

        assertNull(aware.membership);
    }

    @Test
    void fillResolvesRoleOfCurrentAccount() {
        when(authing.accountId()).thenReturn(7L);
        when(authing.isAdmin()).thenReturn(false);
        when(dao.listBySpacesAndAccount(Set.of(21L), 7L))
                .thenReturn(List.of(member(21L, ProjectSpaceRole.OWNER)));
        var aware = new TestAware(21L);

        assembler.fill(aware);

        assertNotNull(aware.membership);
        assertEquals(21L, aware.membership.getSpaceId());
        assertEquals(ProjectSpaceRole.OWNER, aware.membership.getRole());
        assertFalse(aware.membership.isAdmin());
        assertThat(aware.membership.getAccesses()).isNotEmpty();
    }

    @Test
    void fillWithoutMembershipRowKeepsRoleNullAndNoAccess() {
        when(authing.accountId()).thenReturn(7L);
        when(dao.listBySpacesAndAccount(Set.of(21L), 7L)).thenReturn(List.of());
        var aware = new TestAware(21L);

        assembler.fill(aware);

        assertNull(aware.membership.getRole());
        assertThat(aware.membership.getAccesses()).isEmpty();
    }

    @Test
    void fillMarksAdminAndGrantsSpaceAccesses() {
        when(authing.accountId()).thenReturn(7L);
        when(authing.isAdmin()).thenReturn(true);
        when(dao.listBySpacesAndAccount(Set.of(21L), 7L)).thenReturn(List.of());
        var aware = new TestAware(21L);

        assembler.fill(aware);

        assertTrue(aware.membership.isAdmin());
        assertThat(aware.membership.getAccesses()).isNotEmpty();
    }

    static class TestAware implements SpaceMembershipAware {

        private final Long spaceId;

        private ProjectSpaceMembershipVO membership;

        TestAware(Long spaceId) {
            this.spaceId = spaceId;
        }

        @Override
        public Long getSpaceId() {
            return spaceId;
        }

        @Override
        public void setMembership(ProjectSpaceMembershipVO membership) {
            this.membership = membership;
        }
    }
}
