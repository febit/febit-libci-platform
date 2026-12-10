/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.jmodel.po.GitCommitPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class GitCommitDaoTest {

    @Test
    void listByIdsReturnsOnlyRequestedRows(GitCommitDao dao) {
        var rows = SeedData.insertAll(dao, """
                [{"repoId": 9101, "sha": "aaa", "shortSha": "aaa",
                  "title": "a", "message": "a"},
                 {"repoId": 9101, "sha": "bbb", "shortSha": "bbb",
                  "title": "b", "message": "b"}]
                """);

        assertThat(dao.listByIds(List.of(rows.getFirst().getId())))
                .extracting(GitCommitPO::getId)
                .containsExactly(rows.getFirst().getId());
    }

    @Test
    void listByIdsOnEmptyInputReturnsEmpty(GitCommitDao dao) {
        assertThat(dao.listByIds(List.of())).isEmpty();
    }

    @Test
    void findByIdResolvesTheRow(GitCommitDao dao) {
        var rows = SeedData.insertAll(dao, """
                [{"repoId": 9101, "sha": "aaa", "shortSha": "aaa",
                  "title": "a", "message": "a"},
                 {"repoId": 9101, "sha": "bbb", "shortSha": "bbb",
                  "title": "b", "message": "b"}]
                """);

        assertEquals("aaa", dao.findById(rows.getFirst().getId()).getSha());
        assertNull(dao.findById(999L));
    }

    @Test
    void listByPairsMatchesRepoAndShaTogether(GitCommitDao dao) {
        var rows = SeedData.insertAll(dao, """
                [{"repoId": 9101, "sha": "aaa", "shortSha": "aaa",
                  "title": "a", "message": "a"},
                 {"repoId": 9101, "sha": "bbb", "shortSha": "bbb",
                  "title": "b", "message": "b"},
                 {"repoId": 9102, "sha": "aaa", "shortSha": "aaa",
                  "title": "c", "message": "c"}]
                """);
        var repoA = rows.getFirst().getRepoId();
        var repoB = rows.getLast().getRepoId();

        assertThat(dao.listByPairs(Map.of(repoA, List.of("aaa", "bbb"))))
                .extracting(GitCommitPO::getId)
                .containsExactlyInAnyOrder(rows.get(0).getId(), rows.get(1).getId());

        assertThat(dao.listByPairs(Map.of(repoB, List.of("bbb")))).isEmpty();
        assertThat(dao.listByPairs(Map.of(repoA, List.of("ccc")))).isEmpty();
    }

    @Test
    void listByPairsOnEmptyInputReturnsEmpty(GitCommitDao dao) {
        assertThat(dao.listByPairs(Map.of())).isEmpty();
        assertThat(dao.listByPairs(Map.of(9999L, List.of()))).isEmpty();
    }
}
