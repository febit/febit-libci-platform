/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.console.model.aware.GitCommitAware;
import org.febit.libci.platform.console.model.lite.GitCommitLiteVO;
import org.febit.libci.platform.console.repository.dao.GitCommitDao;
import org.febit.libci.platform.jmodel.po.GitCommitPO;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitCommitAssemblerTest {

    private static final Long REPO_ID = 9101L;

    private static final String SHA_HIT = "1a2b3c4d5e6f";

    private static final String SHA_MISS = "9f8e7d6c5b4a";

    @Mock
    private GitCommitDao dao;

    @InjectMocks
    private GitCommitAssembler assembler;

    private static Map<Long, Collection<String>> verifyGrouped(GitCommitDao dao) {
        var captor = ArgumentCaptor.<Map<Long, Collection<String>>>captor();
        verify(dao).listByPairs(captor.capture());
        return captor.getValue();
    }

    private static GitCommitPO commit(Long repoId, String sha) {
        var po = new GitCommitPO();
        po.setRepoId(repoId);
        po.setSha(sha);
        po.setShortSha(sha.substring(0, 7));
        po.setTitle("title of " + sha);
        return po;
    }

    @Test
    void voMapsTheStoredRow() {
        var vo = assembler.vo(commit(REPO_ID, SHA_HIT));

        assertEquals(SHA_HIT, vo.getSha());
        assertEquals("1a2b3c4", vo.getShortSha());
    }

    @Test
    void fillNullAwareIsNoOp() {
        assembler.fill(null);

        verifyNoInteractions(dao);
    }

    @Test
    void fillAllIgnoresNullOrEmptyCollection() {
        assembler.fillAll(null);
        assembler.fillAll(List.of());

        verifyNoInteractions(dao);
    }

    @Test
    void fillAllSkipsLookupWhenKeysIncomplete() {
        assembler.fillAll(List.of(
                new TestAware(null, SHA_HIT),
                new TestAware(REPO_ID, null)));

        verifyNoInteractions(dao);
    }

    @Test
    void fillAllIgnoresNullElements() {
        when(dao.listByPairs(any())).thenReturn(List.of());

        assembler.fillAll(Arrays.asList(null, new TestAware(REPO_ID, SHA_HIT)));

        var grouped = verifyGrouped(dao);
        assertThat(grouped).containsOnlyKeys(REPO_ID);
        assertThat(grouped.get(REPO_ID)).containsExactly(SHA_HIT);
    }

    @Test
    void fillResolvesCommitByRepoAndSha() {
        when(dao.listByPairs(any()))
                .thenReturn(List.of(commit(REPO_ID, SHA_HIT)));
        var hit = new TestAware(REPO_ID, SHA_HIT);
        var miss = new TestAware(REPO_ID, SHA_MISS);

        assembler.fillAll(List.of(hit, miss));

        assertNotNull(hit.gitCommit);
        assertEquals(SHA_HIT, hit.gitCommit.getSha());
        assertEquals("1a2b3c4", hit.gitCommit.getShortSha());
        assertEquals("title of " + SHA_HIT, hit.gitCommit.getTitle());
        assertNull(miss.gitCommit);
    }

    @Test
    void fillQueriesEachRepoOnlyOnceWithDeduplicatedShas() {
        when(dao.listByPairs(any())).thenReturn(List.of());

        assembler.fillAll(List.of(
                new TestAware(REPO_ID, SHA_HIT),
                new TestAware(REPO_ID, SHA_MISS),
                new TestAware(REPO_ID, SHA_HIT)));

        var grouped = verifyGrouped(dao);
        assertThat(grouped.get(REPO_ID))
                .containsExactlyInAnyOrder(SHA_HIT, SHA_MISS);
    }

    static class TestAware implements GitCommitAware {

        private final Long gitRepoId;

        private final String commitSha;

        private GitCommitLiteVO gitCommit;

        TestAware(Long gitRepoId, String commitSha) {
            this.gitRepoId = gitRepoId;
            this.commitSha = commitSha;
        }

        @Override
        public Long getGitRepoId() {
            return gitRepoId;
        }

        @Override
        public String getCommitSha() {
            return commitSha;
        }

        @Override
        public void setGitCommit(GitCommitLiteVO gitCommit) {
            this.gitCommit = gitCommit;
        }
    }
}
