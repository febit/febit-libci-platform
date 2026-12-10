/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class PipelinePlanDaoTest {

    private static final Long REPO = 9101L;
    private static final Long OTHER_REPO = 9102L;

    private static PipelinePlanPO seed(PipelinePlanDao dao, String eventId) {
        return seed(dao, REPO, eventId);
    }

    private static PipelinePlanPO seed(PipelinePlanDao dao, Long gitRepoId, String eventId) {
        return SeedData.insertOne(dao, """
                {"projectId": 1, "gitRepoId": %s, "ref": "main", "commitSha": "0000000",
                 "entry": ".libci.yaml", "eventId": %s}
                """.formatted(gitRepoId, eventId == null ? "null" : "\"" + eventId + "\""));
    }

    @Test
    void listByIdsBatchesAndShortCircuitsOnEmpty(PipelinePlanDao dao) {
        var first = seed(dao, "e-1");
        var second = seed(dao, "e-2");
        seed(dao, "e-3");

        assertThat(dao.listByIds(List.of(first.getId(), second.getId())))
                .extracting(PipelinePlanPO::getEventId)
                .containsExactlyInAnyOrder("e-1", "e-2");
        assertThat(dao.listByIds(List.of())).isEmpty();
    }

    @Test
    void findByIdAndProjectIdResolveTheRow(PipelinePlanDao dao) {
        var po = seed(dao, "e-1");

        assertEquals("e-1", dao.findById(po.getId()).getEventId());
        assertEquals(1L, dao.findProjectIdById(po.getId()));

        assertNull(dao.findById(999L));
        assertNull(dao.findProjectIdById(999L));
    }

    @Test
    void findByPipelineIdResolvesThePlan(PipelinePlanDao dao, PipelineDao pipelineDao) {
        var po = seed(dao, "e-1");
        var pipeline = SeedData.insertOne(pipelineDao, """
                {"projectId": 1, "gitRepoId": %s, "planId": %s, "iid": 1, "status": "created"}
                """.formatted(REPO, po.getId()));

        assertEquals(po.getId(), dao.findByPipelineId(pipeline.getId()).getId());
        assertNull(dao.findByPipelineId(999L));
    }

    @Test
    void findByEventIdResolvesThePlan(PipelinePlanDao dao) {
        var po = seed(dao, "e-1");
        seed(dao, "e-2");

        assertEquals(po.getId(), dao.findByEventId(REPO, "e-1").getId());
        assertNull(dao.findByEventId(REPO, "e-9"));
    }

    @Test
    void listByEventIdsScopesToRepoAndShortCircuitsOnEmpty(PipelinePlanDao dao) {
        var mine = seed(dao, REPO, "e-1");
        var otherRepo = seed(dao, OTHER_REPO, "e-1");
        seed(dao, REPO, "e-3");
        seed(dao, null);

        assertThat(dao.listByEventIds(REPO, List.of("e-1")))
                .extracting(PipelinePlanPO::getId)
                .containsExactly(mine.getId());
        assertThat(dao.listByEventIds(OTHER_REPO, List.of("e-1")))
                .extracting(PipelinePlanPO::getId)
                .containsExactly(otherRepo.getId());
        assertThat(dao.listByEventIds(REPO, List.of())).isEmpty();
    }

    @Test
    void findByEventIdIsScopedByRepo(PipelinePlanDao dao) {
        var mine = seed(dao, REPO, "e-1");
        var other = seed(dao, OTHER_REPO, "e-1");

        assertEquals(mine.getId(), dao.findByEventId(REPO, "e-1").getId());
        assertEquals(other.getId(), dao.findByEventId(OTHER_REPO, "e-1").getId());
    }

    @Test
    void findByEventIdWithNullFindsNothing(PipelinePlanDao dao) {
        seed(dao, null);

        assertNull(dao.findByEventId(REPO, null));
    }
}
