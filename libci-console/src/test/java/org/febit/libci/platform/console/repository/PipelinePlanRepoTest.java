/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.console.model.plan.PipelinePlanFilter;
import org.febit.libci.platform.console.repository.dao.PipelineDao;
import org.febit.libci.platform.console.repository.dao.PipelinePlanDao;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class PipelinePlanRepoTest {

    private static final Long REPO = 9101L;
    private static final Long INSTANCE = 9201L;

    private static PipelinePlanPO seed(PipelinePlanDao dao, String eventId) {
        return SeedData.insertOne(dao, """
                {"projectId": 1, "gitRepoId": %s, "ref": "main", "commitSha": "0000000",
                 "entry": ".libci.yaml", "eventId": "%s"}
                """.formatted(REPO, eventId));
    }

    @Test
    void requireFindAndLookupsResolveTheRow(PipelinePlanDao dao) {
        var repo = new PipelinePlanRepo(dao);
        var po = seed(dao, "e-1");

        assertEquals(po.getId(), repo.require(po.getId()).getId());
        assertEquals(po.getId(), repo.find(po.getId()).getId());
        assertEquals(1L, repo.findProjectIdById(po.getId()));
        assertEquals(po.getId(), repo.findByEventId(REPO, "e-1").getId());

        assertNull(repo.find(999L));
        assertNull(repo.findProjectIdById(999L));
        assertNull(repo.findByEventId(REPO, "nope"));
        assertThatThrownBy(() -> repo.require(999L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void requireByPipelineIdReturnsTheStoredRow(
            PipelinePlanDao dao, PipelineDao pipelineDao) {
        var po = seed(dao, "e-1");
        var pipeline = SeedData.insertOne(pipelineDao, """
                {"projectId": 1, "gitRepoId": %s, "planId": %s, "iid": 1, "status": "created"}
                """.formatted(REPO, po.getId()));

        var result = new PipelinePlanRepo(dao).requireByPipelineId(pipeline.getId());

        assertEquals(po.getId(), result.getId());
        assertEquals(REPO, result.getGitRepoId());
    }

    @Test
    void searchPagesThroughTheFilter(PipelinePlanDao dao) {
        seed(dao, "e-1");
        seed(dao, "e-2");

        var page = new PipelinePlanRepo(dao)
                .search(Pagination.of(1, 1), new PipelinePlanFilter());

        assertThat(page.getRows()).hasSize(1);
    }
}
