/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.console.model.pipeline.PipelineFilter;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class PipelineDaoTest {

    private static final Long REPO_A = 9101L;
    private static final Long REPO_B = 9102L;

    private static long seedProject(ProjectDao dao, long id, Visibility visibility) {
        return SeedData.insertOne(dao, """
                {"spaceId": 100, "rootSpaceId": 100, "name": "p%d", "path": "p%d", "fullPath": "p%d",
                 "visibility": "%s"}
                """.formatted(id, id, id, visibility.name())).getId();
    }

    private static PipelinePO seed(
            PipelineDao dao, long projectId, Long repoId, PipelineStatus status, int iid) {
        return SeedData.insertOne(dao, """
                {"projectId": %d, "gitRepoId": %s, "planId": %d, "iid": %d, "status": "%s"}
                """.formatted(projectId, repoId, projectId * 1000 + iid, iid, status.getValue()));
    }

    @Test
    void countByStatusGroupsByStatus(PipelineDao dao) {
        seed(dao, 1L, REPO_A, PipelineStatus.CREATED, 1);
        seed(dao, 1L, REPO_A, PipelineStatus.SUCCESS, 2);
        seed(dao, 1L, REPO_B, PipelineStatus.SUCCESS, 3);
        seed(dao, 2L, REPO_A, PipelineStatus.FAILED, 1);

        assertThat(dao.countByStatus(1L, null))
                .containsExactlyInAnyOrderEntriesOf(Map.of(
                        PipelineStatus.CREATED, 1,
                        PipelineStatus.SUCCESS, 2));
        assertThat(dao.countByStatus(2L, null))
                .containsExactlyInAnyOrderEntriesOf(Map.of(PipelineStatus.FAILED, 1));
        assertThat(dao.countByStatus(3L, null)).isEmpty();
    }

    @Test
    void countByStatusNarrowsToGivenReposOnlyWhenNonEmpty(PipelineDao dao) {
        seed(dao, 1L, REPO_A, PipelineStatus.SUCCESS, 1);
        seed(dao, 1L, REPO_B, PipelineStatus.FAILED, 2);

        assertThat(dao.countByStatus(1L, List.of(REPO_A)))
                .containsExactlyInAnyOrderEntriesOf(Map.of(PipelineStatus.SUCCESS, 1));

        assertThat(dao.countByStatus(1L, List.of())).hasSize(2);
        assertThat(dao.countByStatus(1L, null)).hasSize(2);
    }

    private static PipelinePO seedWithPlan(PipelineDao dao, long projectId, long planId, int iid) {
        return SeedData.insertOne(dao, """
                {"projectId": %d, "gitRepoId": %s, "planId": %d, "iid": %d, "status": "%s"}
                """.formatted(projectId, REPO_A, planId, iid, PipelineStatus.CREATED.getValue()));
    }

    @Test
    void listByPlanIdsOrdersByIidWithinPlan(PipelineDao dao) {
        var second = seedWithPlan(dao, 1L, 700L, 2);
        var first = seedWithPlan(dao, 1L, 700L, 1);
        var other = seedWithPlan(dao, 1L, 800L, 3);

        assertThat(dao.listByPlanIds(List.of(700L, 800L)))
                .extracting(PipelinePO::getId)
                .containsExactly(first.getId(), second.getId(), other.getId());

        assertThat(dao.listByPlanIds(List.of())).isEmpty();
    }

    @Test
    void findProjectIdByIdResolvesOwner(PipelineDao dao) {
        var po = seed(dao, 7L, REPO_A, PipelineStatus.CREATED, 1);

        assertEquals(7L, dao.findProjectIdById(po.getId()));
        assertNull(dao.findProjectIdById(999L));
    }

    @Test
    void pageAppliesProjectAccessFilter(PipelineDao dao, ProjectDao projectDao, ProjectMemberDao memberDao) {
        var mine = seedProject(projectDao, 1L, Visibility.PRIVATE);
        var publicProject = seedProject(projectDao, 2L, Visibility.PUBLIC);
        var internal = seedProject(projectDao, 3L, Visibility.INTERNAL);
        var foreign = seedProject(projectDao, 4L, Visibility.PRIVATE);
        seed(dao, mine, REPO_A, PipelineStatus.CREATED, 1);
        seed(dao, publicProject, REPO_A, PipelineStatus.CREATED, 1);
        seed(dao, internal, REPO_A, PipelineStatus.CREATED, 1);
        seed(dao, foreign, REPO_A, PipelineStatus.CREATED, 1);
        SeedData.insertOne(memberDao, """
                {"projectId": %d, "accountId": 900}
                """.formatted(mine));

        var filter = new PipelineFilter();
        filter.setAccessBy(900L);

        assertThat(dao.page(Pagination.of(1, 20), filter).getRows())
                .extracting(PipelinePO::getProjectId)
                .containsExactlyInAnyOrder(mine, publicProject, internal);
    }

    @Test
    void pageWithoutAccessBySeesEveryProject(PipelineDao dao, ProjectDao projectDao) {
        var privateProject = seedProject(projectDao, 1L, Visibility.PRIVATE);
        var publicProject = seedProject(projectDao, 2L, Visibility.PUBLIC);
        seed(dao, privateProject, REPO_A, PipelineStatus.CREATED, 1);
        seed(dao, publicProject, REPO_A, PipelineStatus.CREATED, 1);

        assertThat(dao.page(Pagination.of(1, 20), new PipelineFilter()).getRows()).hasSize(2);
    }
}
