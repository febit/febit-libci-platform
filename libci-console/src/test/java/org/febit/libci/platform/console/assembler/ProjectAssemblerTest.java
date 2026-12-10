/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;

import org.febit.libci.platform.console.model.aware.ProjectAware;
import org.febit.libci.platform.console.model.lite.ProjectLiteVO;
import org.febit.libci.platform.console.repository.dao.ProjectDao;
import org.febit.libci.platform.jmodel.po.ProjectPO;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProjectAssemblerTest {

    private static ProjectPO projectPo(long id, String name) {
        var po = new ProjectPO();
        po.setId(id);
        po.setName(name);
        po.setPath(name);
        po.setFullPath(name);
        po.setSpaceId(2L);
        po.setVisibility(null);
        po.setArchived(false);
        po.setDescription("desc");
        po.setAvatarRevision(0);
        return po;
    }

    @Test
    void fillAllResolvesProjectLiteById() {
        var dao = mock(ProjectDao.class);
        when(dao.listByIds(ArgumentMatchers.<Collection<Long>>any())).thenReturn(List.of(projectPo(1L, "alpha")));
        var assembler = new ProjectAssembler(dao, mock(ProjectSpaceAssembler.class));

        var aware = new Aware();
        aware.projectId = 1L;
        assembler.fillAll(List.of(aware));

        assertNotNull(aware.project);
        assertEquals(1L, aware.project.getId());
        assertEquals("alpha", aware.project.getName());
    }

    @Test
    void fillAllLeavesNullWhenProjectAbsent() {
        var dao = mock(ProjectDao.class);
        when(dao.listByIds(ArgumentMatchers.<Collection<Long>>any())).thenReturn(List.of());
        var assembler = new ProjectAssembler(dao, mock(ProjectSpaceAssembler.class));

        var aware = new Aware();
        aware.projectId = 99L;
        assembler.fillAll(List.of(aware));

        assertNull(aware.project);
    }

    @Test
    void fillAllSkipsNullProjectId() {
        var dao = mock(ProjectDao.class);
        var assembler = new ProjectAssembler(dao, mock(ProjectSpaceAssembler.class));

        var aware = new Aware();
        aware.projectId = null;
        assembler.fillAll(List.of(aware));

        assertNull(aware.project);
        verify(dao, never()).listByIds(ArgumentMatchers.<Collection<Long>>any());
    }

    static class Aware implements ProjectAware {
        Long projectId;
        ProjectLiteVO project;

        @Override
        public Long getProjectId() {
            return projectId;
        }

        @Override
        public void setProject(ProjectLiteVO project) {
            this.project = project;
        }
    }
}
