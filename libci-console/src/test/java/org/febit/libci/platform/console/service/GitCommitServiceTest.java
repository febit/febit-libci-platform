/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.git.GitDataSource;
import org.febit.libci.platform.console.model.commit.GitCommitFilter;
import org.febit.libci.platform.console.model.commit.GitCommitQueryForm;
import org.febit.libci.platform.console.repository.GitCommitRepo;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.jmodel.po.GitCommitPO;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitCommitServiceTest {

    private static final Long REPO_ID = 3L;

    @Mock
    private GitRepoRepo repoRepo;
    @Mock
    private GitCommitRepo commitRepo;
    @Mock
    private RemoteRepoReadService remoteReadService;

    @InjectMocks
    private GitCommitService service;

    private final Pagination page = new Pagination();

    @Test
    void localSearchRequiresTheRepoAndFiltersByIt() {
        var expected = Page.<GitCommitPO>of(page, 0, List.of());
        when(commitRepo.search(eq(page), any(GitCommitFilter.class))).thenReturn(expected);
        var form = new GitCommitQueryForm();
        form.setSource(GitDataSource.LOCAL);

        assertSame(expected, service.search(REPO_ID, form, page));

        verify(repoRepo).require(REPO_ID);
        var captor = ArgumentCaptor.forClass(GitCommitFilter.class);
        verify(commitRepo).search(eq(page), captor.capture());
        assertEquals(REPO_ID, captor.getValue().getRepoId());
        verifyNoInteractions(remoteReadService);
    }

    @Test
    void remoteSearchDelegatesWithoutLocalRequire() {
        var stored = Page.<GitCommitPO>of(page, 0, List.of());
        when(remoteReadService.listCommits(eq(REPO_ID), eq("main"), eq(page))).thenReturn(stored);
        var form = new GitCommitQueryForm();
        form.setSource(GitDataSource.REMOTE);
        form.setRef("main");

        assertSame(stored, service.search(REPO_ID, form, page));

        verifyNoInteractions(repoRepo, commitRepo);
    }
}
