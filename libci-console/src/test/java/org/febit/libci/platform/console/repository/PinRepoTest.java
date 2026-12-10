/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.domain.pin.PinTargetType;
import org.febit.libci.platform.console.repository.dao.GitRepoDao;
import org.febit.libci.platform.console.repository.dao.PinDao;
import org.febit.libci.platform.console.repository.dao.ProjectDao;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.po.ProjectPO;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PinRepoTest {

    private static final long ACCOUNT_ID = 7L;
    private static final String KEY = "home";
    private static final Long REPO_ID = 9101L;

    @Mock
    private AppAuth auth;
    @Mock
    private PinDao dao;
    @Mock
    private ProjectDao projectDao;
    @Mock
    private GitRepoDao gitRepoDao;

    @InjectMocks
    private PinRepo repo;

    private void userAuth() {
        lenient().when(auth.kind()).thenReturn(SubjectKind.USER);
        lenient().when(auth.sid()).thenReturn(ACCOUNT_ID);
    }

    @Test
    void listAsProjects_keepsPinOrder() {
        userAuth();
        var first = new ProjectPO();
        first.setId(11L);
        first.setAvatarRevision(0);
        var second = new ProjectPO();
        second.setId(12L);
        second.setAvatarRevision(0);
        when(dao.findTargetsByAccountTypeScene(ACCOUNT_ID, PinTargetType.PROJECT, KEY))
                .thenReturn(List.of(11L, 12L));
        when(projectDao.listByIds(List.of(11L, 12L))).thenReturn(List.of(second, first));

        var pos = repo.listAsProjects(KEY);

        assertThat(pos).extracting(ProjectPO::getId).containsExactly(11L, 12L);
    }

    @Test
    void listAsProjects_returnsEmptyWithoutPins() {
        userAuth();
        when(dao.findTargetsByAccountTypeScene(ACCOUNT_ID, PinTargetType.PROJECT, KEY)).thenReturn(null);

        assertThat(repo.listAsProjects(KEY)).isEmpty();
        verifyNoInteractions(projectDao);
    }

    @Test
    void listAsGitRepos_keepsPinOrder() {
        userAuth();
        var po = new GitRepoPO();
        po.setId(REPO_ID);
        when(dao.findTargetsByAccountTypeScene(ACCOUNT_ID, PinTargetType.GIT_REPO, KEY))
                .thenReturn(List.of(REPO_ID));
        when(gitRepoDao.listByIds(List.of(REPO_ID))).thenReturn(List.of(po));

        var pos = repo.listAsGitRepos(KEY);

        assertEquals(1, pos.size());
        assertEquals(REPO_ID, pos.getFirst().getId());
    }

    @Test
    void list_rejectsNonUserSubject() {
        when(auth.kind()).thenReturn(SubjectKind.BOT);

        var ex = assertThrows(RuntimeException.class, () -> repo.listAsProjects(KEY));

        assertThat(ex).hasMessageContaining("Unsupported subject kind");
    }

    @Test
    void put_rejectsBlankKey() {
        userAuth();

        var ex = assertThrows(RuntimeException.class,
                () -> repo.put(PinTargetType.PROJECT, "  ", List.of(11L)));

        assertThat(ex).hasMessageContaining("Pin scene must not be blank");
        verify(dao, never()).upsertTargets(ArgumentMatchers.any(),
                ArgumentMatchers.any(), ArgumentMatchers.any(),
                ArgumentMatchers.any());
    }

    @Test
    void put_deletesPinsWhenListBecomesEmpty() {
        userAuth();

        repo.put(PinTargetType.PROJECT, KEY, List.of());

        verify(dao).deleteByAccountTypeScene(ACCOUNT_ID, PinTargetType.PROJECT, KEY);
        verify(dao, never()).upsertTargets(ArgumentMatchers.any(),
                ArgumentMatchers.any(), ArgumentMatchers.any(),
                ArgumentMatchers.any());
    }

    @Test
    void put_upsertsDistinctIds() {
        userAuth();

        repo.put(PinTargetType.PROJECT, KEY, List.of(11L, 12L, 11L));

        verify(dao).upsertTargets(ACCOUNT_ID, PinTargetType.PROJECT, KEY, List.of(11L, 12L));
    }

    @Test
    void put_keepsGitRepoPinScope() {
        userAuth();

        repo.put(PinTargetType.GIT_REPO, KEY, Set.of(REPO_ID));

        verify(dao).upsertTargets(ACCOUNT_ID, PinTargetType.GIT_REPO, KEY, List.of(REPO_ID));
    }

    @Test
    void requireGitReposInProject_acceptsAllIdsFromProject() {
        when(dao.findGitRepoIdsByProject(11L, Set.of(REPO_ID))).thenReturn(List.of(REPO_ID));

        repo.requireGitReposInProject(11L, List.of(REPO_ID, REPO_ID));
    }

    @Test
    void requireGitReposInProject_rejectsForeignRepo() {
        when(dao.findGitRepoIdsByProject(11L, Set.of(REPO_ID))).thenReturn(List.of());

        var ex = assertThrows(RuntimeException.class,
                () -> repo.requireGitReposInProject(11L, List.of(REPO_ID)));

        assertThat(ex).hasMessageContaining("is not in project");
    }
}
