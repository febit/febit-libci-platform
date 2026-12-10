/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.jmodel.po.StagePO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class StageDaoTest {

    private static StagePO seed(StageDao dao, long pipelineId, int stageIid, String name) {
        return SeedData.insertOne(dao, """
                {"projectId": 1, "pipelineId": %d, "stageIid": %d, "name": "%s"}
                """.formatted(pipelineId, stageIid, name));
    }

    @Test
    void listByPipelineIdReturnsEveryStageOfThatPipeline(StageDao dao) {
        seed(dao, 10L, 1, "build");
        seed(dao, 10L, 2, "test");
        seed(dao, 20L, 1, "other");

        assertThat(dao.listByPipelineId(10L))
                .extracting(StagePO::getName)
                .containsExactlyInAnyOrder("build", "test");
        assertThat(dao.listByPipelineId(20L))
                .extracting(StagePO::getName)
                .containsExactly("other");
        assertThat(dao.listByPipelineId(99L)).isEmpty();
    }

    @Test
    void listByPipelineIdsBatchesAndShortCircuitsOnEmpty(StageDao dao) {
        seed(dao, 10L, 1, "build");
        seed(dao, 20L, 1, "other");
        seed(dao, 30L, 1, "untouched");

        assertThat(dao.listByPipelineIds(List.of(10L, 20L)))
                .extracting(StagePO::getPipelineId)
                .containsExactlyInAnyOrder(10L, 20L);
        assertThat(dao.listByPipelineIds(List.of())).isEmpty();
    }

    @Test
    void findProjectIdByIdResolvesOwner(StageDao dao) {
        var po = seed(dao, 10L, 1, "build");

        assertEquals(1L, dao.findProjectIdById(po.getId()));
        assertNull(dao.findProjectIdById(UUID.randomUUID()));
    }
}
