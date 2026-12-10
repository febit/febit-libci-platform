/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.pin.PinTargetType;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class PinDaoTest {

    private static List<Long> projects(PinDao dao, long accountId, String scene) {
        return PinTargetType.PROJECT.convert(
                dao.findTargetsByAccountTypeScene(accountId, PinTargetType.PROJECT, scene));
    }

    @Test
    void upsertTargetsInsertsThenReplacesTheSameKey(PinDao dao) {
        dao.upsertTargets(1L, PinTargetType.PROJECT, "default", List.of(1L, 2L));

        assertThat(dao.listAll()).hasSize(1);
        assertThat(projects(dao, 1L, "default")).containsExactly(1L, 2L);

        dao.upsertTargets(1L, PinTargetType.PROJECT, "default", List.of(3L));

        assertThat(dao.listAll()).hasSize(1);
        assertThat(projects(dao, 1L, "default")).containsExactly(3L);
    }

    @Test
    void targetsRoundTripThroughJsonb(PinDao dao) {
        dao.upsertTargets(1L, PinTargetType.PROJECT, "default", List.of(11L, 22L));

        assertThat(projects(dao, 1L, "default")).containsExactly(11L, 22L);
    }

    @Test
    void gitRepoTargetsRoundTripAsIds(PinDao dao) {
        var repoIds = List.of(9101L, 9102L);

        dao.upsertTargets(1L, PinTargetType.GIT_REPO, "pinned", repoIds);

        assertThat(PinTargetType.GIT_REPO.<List<Long>>convert(
                dao.findTargetsByAccountTypeScene(1L, PinTargetType.GIT_REPO, "pinned")))
                .containsExactlyElementsOf(repoIds);
    }

    @Test
    void findsOnlyTheGivenAccount(PinDao dao) {
        dao.upsertTargets(1L, PinTargetType.PROJECT, "default", List.of(11L));
        dao.upsertTargets(2L, PinTargetType.PROJECT, "default", List.of(22L));

        assertThat(projects(dao, 1L, "default")).containsExactly(11L);
        assertThat(projects(dao, 2L, "default")).containsExactly(22L);
        assertNull(dao.findTargetsByAccountTypeScene(1L, PinTargetType.PROJECT, "missing"));
        assertNull(dao.findTargetsByAccountTypeScene(999L, PinTargetType.PROJECT, "default"));
    }

    @Test
    void findsOnlyTheGivenTargetType(PinDao dao) {
        var repoIds = List.of(9101L);
        dao.upsertTargets(1L, PinTargetType.PROJECT, "default", List.of(11L));
        dao.upsertTargets(1L, PinTargetType.GIT_REPO, "default", repoIds);

        assertThat(projects(dao, 1L, "default")).containsExactly(11L);
        assertThat(PinTargetType.GIT_REPO.<List<Long>>convert(
                dao.findTargetsByAccountTypeScene(1L, PinTargetType.GIT_REPO, "default")))
                .containsExactlyElementsOf(repoIds);
    }

    @Test
    void findGitRepoIdsByProjectScopesToProjectAndSkipsSoftDeleted(PinDao dao, GitRepoDao gitRepoDao) {
        var mine = SeedData.insertOne(gitRepoDao, """
                {"projectId": 11, "instanceId": 9201, "path": "/mine", "name": "mine"}
                """);
        var other = SeedData.insertOne(gitRepoDao, """
                {"projectId": 12, "instanceId": 9201, "path": "/other", "name": "other"}
                """);
        var deleted = SeedData.insertOne(gitRepoDao, """
                {"projectId": 11, "instanceId": 9201, "path": "/gone", "name": "gone",
                 "deletedAt": "2026-01-01T00:00:00Z"}
                """);

        assertThat(dao.findGitRepoIdsByProject(11L, List.of(mine.getId(), other.getId(), deleted.getId())))
                .containsExactly(mine.getId());
        assertThat(dao.findGitRepoIdsByProject(11L, List.of())).isEmpty();
    }

    @Test
    void deleteByAccountTypeSceneRemovesOnlyThatKey(PinDao dao) {
        dao.upsertTargets(1L, PinTargetType.PROJECT, "a", List.of(1L));
        dao.upsertTargets(1L, PinTargetType.PROJECT, "b", List.of(2L));
        dao.upsertTargets(2L, PinTargetType.PROJECT, "a", List.of(3L));

        dao.deleteByAccountTypeScene(1L, PinTargetType.PROJECT, "a");

        assertNull(dao.findTargetsByAccountTypeScene(1L, PinTargetType.PROJECT, "a"));
        assertThat(projects(dao, 1L, "b")).containsExactly(2L);
        assertThat(projects(dao, 2L, "a")).containsExactly(3L);
    }
}
