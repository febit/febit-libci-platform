/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.pipeline.PipelinePlanOptions;
import org.febit.libci.platform.common.domain.pipeline.PipelineSource;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.test.db.RealPostgresTest;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@RealPostgresTest
class PipelinePlanDaoTest {

    private static final Long REPO_ID = 9101L;

    private static PipelinePlanPO plan(String eventId) {
        var po = new PipelinePlanPO();
        po.setProjectId(1L);
        po.setGitRepoId(REPO_ID);
        po.setRef("refs/heads/main");
        po.setCommitSha("9c64ee70aa4c1de58dfb0e35e1a9bdb2a1b9f2d4");
        po.setCommitTitle("");
        po.setSource(PipelineSource.PUSH);
        po.setName("");
        po.setEntry(".libci.yaml");
        po.setEventId(eventId);
        po.setStageCount(1);
        po.setJobCount(1);
        po.setStages(List.of());
        po.setRelations(List.of());
        po.setInputs(Map.of());
        po.setDeclaredVars(Map.of());
        po.setOptions(new PipelinePlanOptions());
        po.setCreatedAt(Instant.now());
        return po;
    }

    private static long countByEventId(PipelinePlanDao dao, String eventId) {
        return dao.conf().dsl().selectFrom(dao.table()).fetchStream()
                .filter(row -> eventId.equals(row.get("event_id")))
                .count();
    }

    @Test
    void insertFillsGeneratedId(PipelinePlanDao dao) {
        var po = plan("evt-1");

        dao.insert(po);

        assertNotNull(po.getId());
        assertEquals(po.getId(), dao.findByEventId(REPO_ID, "evt-1").getId());
    }

    @Test
    void insertOnSameEventIdLeavesIdNullAndKeepsOneRow(PipelinePlanDao dao) {
        var first = plan("evt-2");
        dao.insert(first);

        var second = plan("evt-2");
        dao.insert(second);

        assertNull(second.getId());
        assertEquals(1, countByEventId(dao, "evt-2"));
        assertEquals(first.getId(), dao.findByEventId(REPO_ID, "evt-2").getId());
    }

    @Test
    void findByEventIdReturnsNullWhenAbsent(PipelinePlanDao dao) {
        assertNull(dao.findByEventId(REPO_ID, "evt-none"));
    }

    @Test
    void insertScopesTheEventIdConflictToTheRepo(PipelinePlanDao dao) {
        var first = plan("evt-3");
        dao.insert(first);

        var other = plan("evt-3");
        other.setGitRepoId(9102L);
        dao.insert(other);

        assertNotNull(other.getId());
        assertEquals(first.getId(), dao.findByEventId(REPO_ID, "evt-3").getId());
        assertEquals(other.getId(), dao.findByEventId(other.getGitRepoId(), "evt-3").getId());
    }

    @Test
    void insertWithoutEventIdAlwaysCreatesANewRow(PipelinePlanDao dao) {
        var first = plan(null);
        dao.insert(first);
        var second = plan(null);
        dao.insert(second);

        assertNotNull(first.getId());
        assertNotNull(second.getId());
        assertNotEquals(first.getId(), second.getId());
        assertNull(dao.findByEventId(REPO_ID, null));
    }
}
