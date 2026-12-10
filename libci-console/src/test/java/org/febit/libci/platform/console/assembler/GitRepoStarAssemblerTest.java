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
import org.febit.libci.platform.console.model.aware.GitRepoStarAware;
import org.febit.libci.platform.console.repository.dao.GitRepoStarDao;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitRepoStarAssemblerTest {

    private static final Long REPO_ID = 9101L;

    private static final Long OTHER_ID = 9102L;

    @Mock
    private ProjectAuthing authing;
    @Mock
    private GitRepoStarDao dao;

    @InjectMocks
    private GitRepoStarAssembler assembler;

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
    void fillAllSkipsLookupWhenNoRepoId() {
        var aware = new TestAware(null);

        assembler.fillAll(List.of(aware));

        verifyNoInteractions(dao);
        assertNull(aware.starred);
    }

    @Test
    void fillMarksOnlyStarredRepos() {
        when(authing.accountId()).thenReturn(7L);
        when(dao.listGitRepoIdsByAccount(7L)).thenReturn(List.of(REPO_ID));
        var starred = new TestAware(REPO_ID);
        var notStarred = new TestAware(OTHER_ID);

        assembler.fillAll(List.of(starred, notStarred));

        assertTrue(starred.starred);
        assertFalse(notStarred.starred);
    }

    static class TestAware implements GitRepoStarAware {

        private final Long gitRepoId;

        private Boolean starred;

        TestAware(Long gitRepoId) {
            this.gitRepoId = gitRepoId;
        }

        @Override
        public Long getGitRepoId() {
            return gitRepoId;
        }

        @Override
        public void setStarred(Boolean starred) {
            this.starred = starred;
        }
    }
}
