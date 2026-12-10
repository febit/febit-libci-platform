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

import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.aware.ProjectStarAware;
import org.febit.libci.platform.console.repository.dao.ProjectStarDao;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectStarAssemblerTest {

    @Mock
    private ProjectAuthing authing;
    @Mock
    private ProjectStarDao dao;

    @InjectMocks
    private ProjectStarAssembler assembler;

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
        assertNull(aware.starred);
    }

    @Test
    void fillMarksOnlyStarredProjects() {
        when(authing.accountId()).thenReturn(7L);
        when(dao.listProjectIdsByAccount(7L)).thenReturn(List.of(11L));
        var starred = new TestAware(11L);
        var notStarred = new TestAware(12L);

        assembler.fillAll(List.of(starred, notStarred));

        assertTrue(starred.starred);
        assertFalse(notStarred.starred);
    }

    @Test
    void fillAllWithoutProjectIdsDoesNotQueryStars() {
        when(authing.accountId()).thenReturn(7L);

        assembler.fillAll(List.of(new TestAware(null)));

        verifyNoInteractions(dao);
    }

    static class TestAware implements ProjectStarAware {

        private final Long projectId;

        private Boolean starred;

        TestAware(Long projectId) {
            this.projectId = projectId;
        }

        @Override
        public Long getProjectId() {
            return projectId;
        }

        @Override
        public void setStarred(Boolean starred) {
            this.starred = starred;
        }
    }
}
