/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.runner.RunnerAccessLevel;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.jmodel.po.RunnerPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class RunnerDaoTest {

    private static List<Long> idsOf(List<RunnerPO> runners) {
        return runners.stream().map(RunnerPO::getId).toList();
    }

    @Test
    void findByIdAndListByIdsSkipDeregisteredRunners(RunnerDao dao) {
        var runners = SeedData.insertAll(dao, """
                [{"scope": "SYSTEM", "name": "gone"}, {"scope": "SYSTEM", "name": "kept"}]
                """);
        var deleted = runners.getFirst().getId();

        assertEquals(1, dao.deleteById(deleted, Auths.SYSTEM));

        assertNull(dao.findById(deleted));
        assertThat(dao.listByIds(idsOf(runners))).extracting(RunnerPO::getName)
                .containsExactly("kept");
    }

    @Test
    void listByIdsOnEmptyInputReturnsEmpty(RunnerDao dao) {
        assertThat(dao.listByIds(List.of())).isEmpty();
    }

    @Test
    void existsInScopeCountsLiveRunnersOfTheGivenScopeOnly(RunnerDao dao) {
        var runners = SeedData.insertAll(dao, """
                [{"scope": "SYSTEM"},
                 {"scope": "PROJECT", "projectId": 7},
                 {"scope": "GIT_REPO", "gitRepoId": 9101}]
                """);
        var system = runners.get(0).getId();
        var project = runners.get(1).getId();
        var repo = runners.get(2).getId();
        var repoId = runners.get(2).getGitRepoId();

        assertTrue(dao.existsInScope(RunnerScope.SYSTEM, null, null, system));
        assertFalse(dao.existsInScope(RunnerScope.PROJECT, 7L, null, system));
        assertTrue(dao.existsInScope(RunnerScope.PROJECT, 7L, null, project));
        assertFalse(dao.existsInScope(RunnerScope.PROJECT, 8L, null, project));
        assertTrue(dao.existsInScope(RunnerScope.GIT_REPO, null, repoId, repo));

        dao.deleteById(system, Auths.SYSTEM);
        assertFalse(dao.existsInScope(RunnerScope.SYSTEM, null, null, system));
    }

    @Test
    void updatesOnlyTouchProvidedFieldsAndStampAudit(RunnerDao dao) {
        var id = SeedData.insertOne(dao, """
                {"scope": "SYSTEM", "name": "before", "description": "before"}
                """).getId();

        assertEquals(1, dao.updateBase(id, null, "after", Auths.SYSTEM));

        var afterBase = dao.findById(id);
        assertEquals("before", afterBase.getName());
        assertEquals("after", afterBase.getDescription());
        assertEquals(Auths.SYSTEM.identifier(), afterBase.getUpdatedBy());
        assertNotNull(afterBase.getUpdatedAt());

        assertEquals(1, dao.updatePolicy(id, RunnerAccessLevel.NOT_PROTECTED, true, 600, Auths.SYSTEM));
        assertEquals(1, dao.updateMaintenance(id, false, true, "maintenance", Auths.SYSTEM));

        var afterPolicy = dao.findById(id);
        assertEquals(RunnerAccessLevel.NOT_PROTECTED, afterPolicy.getAccessLevel());
        assertTrue(afterPolicy.getRunUntagged());
        assertEquals(600, afterPolicy.getTimeoutMaxSec());
        assertFalse(afterPolicy.getEnabled());
        assertTrue(afterPolicy.getLocked());
        assertEquals("maintenance", afterPolicy.getMaintenanceNote());
    }

    @Test
    void updatePolicyAndMaintenanceLeaveOmittedColumnsUntouched(RunnerDao dao) {
        var id = SeedData.insertOne(dao, """
                {"scope": "SYSTEM", "name": "before"}
                """).getId();

        assertEquals(1, dao.updatePolicy(id, null, null, 300, Auths.SYSTEM));
        assertEquals(1, dao.updateMaintenance(id, null, false, null, Auths.SYSTEM));

        var after = dao.findById(id);
        assertNull(after.getAccessLevel());
        assertFalse(after.getRunUntagged());
        assertEquals(300, after.getTimeoutMaxSec());
        assertTrue(after.getEnabled());
        assertFalse(after.getLocked());
        assertNull(after.getMaintenanceNote());
    }

    @Test
    void updateTagsWithNullAffectsNoRow(RunnerDao dao) {
        var id = SeedData.insertOne(dao, """
                {"scope": "SYSTEM", "tags": ["linux"]}
                """).getId();

        assertEquals(0, dao.updateTags(id, null, Auths.SYSTEM));
        assertThat(dao.findById(id).getTags()).containsExactly("linux");

        assertEquals(1, dao.updateTags(id, List.of("docker", "x64"), Auths.SYSTEM));
        assertThat(dao.findById(id).getTags()).containsExactly("docker", "x64");
    }

    @Test
    void updatesOnDeregisteredRunnerAffectNoRow(RunnerDao dao) {
        var id = SeedData.insertOne(dao, """
                {"scope": "SYSTEM", "name": "gone"}
                """).getId();
        dao.deleteById(id, Auths.SYSTEM);

        assertEquals(0, dao.updateBase(id, "after", null, Auths.SYSTEM));
        assertEquals(0, dao.updatePolicy(id, RunnerAccessLevel.NOT_PROTECTED, null, null, Auths.SYSTEM));
        assertEquals(0, dao.updateMaintenance(id, false, null, null, Auths.SYSTEM));
        assertEquals(0, dao.updateTags(id, List.of("docker"), Auths.SYSTEM));
    }

    @Test
    void deregisterByScopeOnlyTouchesTheMatchingActiveRunners(RunnerDao dao) {
        var runners = SeedData.insertAll(dao, """
                [{"scope": "PROJECT", "projectId": 7},
                 {"scope": "PROJECT", "projectId": 8},
                 {"scope": "GIT_REPO", "gitRepoId": 9101},
                 {"scope": "GIT_REPO", "gitRepoId": 9102}]
                """);

        assertEquals(1, dao.deregisterByProject(7L, Auths.SYSTEM));
        assertEquals(1, dao.deregisterByRepoIds(List.of(9101L), Auths.SYSTEM));
        assertEquals(0, dao.deregisterByRepoIds(List.of(), Auths.SYSTEM));

        assertNull(dao.findById(runners.get(0).getId()));
        assertNull(dao.findById(runners.get(2).getId()));
        assertNotNull(dao.findById(runners.get(1).getId()));
        assertNotNull(dao.findById(runners.get(3).getId()));
    }

    @Test
    void countByMaintenanceCountsOrthogonalDimensions(RunnerDao dao) {
        var runners = SeedData.insertAll(dao, """
                [{"scope": "SYSTEM", "name": "active"},
                 {"scope": "SYSTEM", "name": "locked"},
                 {"scope": "SYSTEM", "name": "paused-and-locked"},
                 {"scope": "SYSTEM", "name": "gone"}]
                """);
        dao.updateMaintenance(runners.get(1).getId(), null, true, null, Auths.SYSTEM);
        dao.updateMaintenance(runners.get(2).getId(), false, true, null, Auths.SYSTEM);
        dao.deleteById(runners.get(3).getId(), Auths.SYSTEM);

        var counts = dao.countByMaintenance();
        assertEquals(2, counts.enabled());
        assertEquals(1, counts.paused());
        assertEquals(2, counts.locked());
        assertEquals(1, counts.deregistered());
    }
}
