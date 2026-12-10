/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.access.GitRepoAccess;
import org.febit.libci.platform.common.domain.access.ProjectAccess;
import org.febit.libci.platform.common.domain.pin.PinTargetType;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.repository.PinRepo;

import java.util.List;
import java.util.Set;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class PinServiceTest {

    private static final String KEY = "home";
    private static final Long REPO_ID = 9101L;

    @Mock
    private PinRepo repo;
    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private ProjectAuthing authing;

    @InjectMocks
    private PinService service;

    @Test
    void putProjectIds_rejectsOverLimitBeforeAnyLookup() {
        var tooMany = LongStream.rangeClosed(1, PinService.MAX_PROJECT_PIN_SIZE + 1).boxed().toList();

        var ex = assertThrows(RuntimeException.class, () -> service.putProjectIds(KEY, tooMany));

        assertThat(ex).hasMessageContaining("exceed limit");
        verifyNoInteractions(authing, repo);
    }

    @Test
    void putProjectIds_checksAccessForEachDistinctId() {
        service.putProjectIds(KEY, List.of(11L, 11L, 12L));

        verify(authing.project()).ensure(ProjectAccess.VIEW, 11L);
        verify(authing.project()).ensure(ProjectAccess.VIEW, 12L);
        verify(repo).put(PinTargetType.PROJECT, KEY, Set.of(11L, 12L));
    }

    @Test
    void putProjectIds_delegatesEmptyList() {
        service.putProjectIds(KEY, List.of());

        verify(repo).put(PinTargetType.PROJECT, KEY, Set.of());
    }

    @Test
    void putProjectGitRepoIds_rejectsOverLimitBeforeAnyLookup() {
        var tooMany = LongStream.rangeClosed(1, PinService.MAX_PROJECT_GIT_REPO_PIN_SIZE + 1)
                .mapToObj(i -> i)
                .toList();

        var ex = assertThrows(RuntimeException.class, () -> service.putProjectGitRepoIds(11L, tooMany));

        assertThat(ex).hasMessageContaining("exceed limit");
        verifyNoInteractions(authing, repo);
    }

    @Test
    void putProjectGitRepoIds_rejectsRepoOfAnotherProject() {
        doThrow(new RuntimeException("Git repo is not in project"))
                .when(repo).requireGitReposInProject(anyLong(), anyCollection());

        var ex = assertThrows(RuntimeException.class,
                () -> service.putProjectGitRepoIds(11L, List.of(REPO_ID)));

        assertThat(ex).hasMessageContaining("is not in project");
        verify(repo, never()).put(ArgumentMatchers.any(),
                ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    void putProjectGitRepoIds_acceptsRepoOfProject() {
        service.putProjectGitRepoIds(11L, List.of(REPO_ID));

        verify(repo).requireGitReposInProject(11L, Set.of(REPO_ID));
        verify(authing.gitRepos()).ensure(GitRepoAccess.VIEW, REPO_ID);
        verify(repo).put(ArgumentMatchers.eq(PinTargetType.GIT_REPO), ArgumentMatchers.any(),
                ArgumentMatchers.eq(Set.of(REPO_ID)));
    }
}
