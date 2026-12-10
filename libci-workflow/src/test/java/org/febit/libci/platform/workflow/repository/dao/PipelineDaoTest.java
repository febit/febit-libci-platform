/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;
import org.febit.libci.platform.workflow.contract.state.PipelineState;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class PipelineDaoTest {

    private static final Long REPO_ID = 9101L;

    private static PipelinePO seed(PipelineDao dao, long projectId, int iid, PipelineStatus status) {
        return SeedData.insertOne(dao, """
                {"projectId": %d, "planId": %d, "iid": %d, "gitRepoId": %s, "status": "%s"}
                """.formatted(projectId, projectId * 1000 + iid, iid, REPO_ID, status.getValue()));
    }

    private static PipelineState state(PipelineStatus status) {
        return PipelineState.builder()
                .status(status)
                .initiatedAt(Instant.parse("2026-01-01T00:00:00Z"))
                .build();
    }

    @Test
    void nextIidStartsAtOneAndFollowsTheProjectMaximum(PipelineDao dao) {
        assertEquals(1, dao.nextIid(1L));

        seed(dao, 1L, 1, PipelineStatus.CREATED);
        seed(dao, 1L, 7, PipelineStatus.SUCCESS);
        seed(dao, 2L, 3, PipelineStatus.CREATED);

        assertEquals(8, dao.nextIid(1L));
        assertEquals(4, dao.nextIid(2L));
        assertEquals(1, dao.nextIid(3L));
    }

    @Test
    void patchAcceptInitialRevisionAndAdvancesOnEveryNewerOne(PipelineDao dao) {
        var po = seed(dao, 1L, 1, PipelineStatus.CREATED);
        var stub = PipelineStub.of(po.getId());

        assertTrue(dao.patch(stub, state(PipelineStatus.RUNNING), 1));
        assertEquals(1L, dao.findById(po.getId()).getStatusRevision());

        assertTrue(dao.patch(stub, state(PipelineStatus.SUCCESS), 2));
        var after = dao.findById(po.getId());
        assertEquals(PipelineStatus.SUCCESS, after.getStatus());
        assertEquals(2L, after.getStatusRevision());
    }

    @Test
    void patchWritesCanceledByFromState(PipelineDao dao) {
        var po = seed(dao, 1L, 1, PipelineStatus.CREATED);
        var stub = PipelineStub.of(po.getId());
        var state = state(PipelineStatus.CANCELING).toBuilder()
                .canceledBy("user:9")
                .build();

        assertTrue(dao.patch(stub, state, 1));

        assertEquals("user:9", dao.findById(po.getId()).getCanceledBy());
    }

    @Test
    void patchOnStaleRevisionLeavesTheRowUntouched(PipelineDao dao) {
        var po = seed(dao, 1L, 1, PipelineStatus.CREATED);
        var stub = PipelineStub.of(po.getId());
        dao.patch(stub, state(PipelineStatus.RUNNING), 5);

        assertFalse(dao.patch(stub, state(PipelineStatus.FAILED), 5));
        assertFalse(dao.patch(stub, state(PipelineStatus.FAILED), 4));

        var after = dao.findById(po.getId());
        assertEquals(PipelineStatus.RUNNING, after.getStatus());
        assertEquals(5L, after.getStatusRevision());
    }

    @Test
    void patchMissesUnknownPipeline(PipelineDao dao) {
        assertFalse(dao.patch(PipelineStub.of(999L), state(PipelineStatus.RUNNING), 1));
    }

    @Test
    void patchStampsStartedAtOnRunningAndCompletedAtOnTerminal(PipelineDao dao) {
        var po = seed(dao, 1L, 1, PipelineStatus.CREATED);
        var stub = PipelineStub.of(po.getId());
        var startedAt = Instant.parse("2026-01-01T00:00:00Z");
        var completedAt = Instant.parse("2026-01-01T00:05:00Z");

        assertTrue(dao.patch(stub, PipelineState.builder()
                .status(PipelineStatus.RUNNING)
                .startedAt(startedAt)
                .initiatedAt(startedAt)
                .build(), 1));

        var running = dao.findById(po.getId());
        assertEquals(startedAt, running.getStartedAt());
        assertNull(running.getCompletedAt());

        assertTrue(dao.patch(stub, PipelineState.builder()
                .status(PipelineStatus.SUCCESS)
                .startedAt(startedAt)
                .completedAt(completedAt)
                .initiatedAt(startedAt)
                .build(), 2));

        var success = dao.findById(po.getId());
        assertEquals(completedAt, success.getCompletedAt());
        assertNull(success.getFailureReason());
    }

    @Test
    void patchKeepsBothTimestampsEmptyForTheNonStartableStatuses(PipelineDao dao) {
        var po = seed(dao, 1L, 1, PipelineStatus.CREATED);
        var stub = PipelineStub.of(po.getId());
        var revision = 1L;

        for (var status : List.of(
                PipelineStatus.CREATED, PipelineStatus.CANCELING, PipelineStatus.RETRY_RESETTING)) {
            assertTrue(dao.patch(stub, state(status), revision++));
        }

        var after = dao.findById(po.getId());
        assertEquals(PipelineStatus.RETRY_RESETTING, after.getStatus());
        assertNull(after.getStartedAt());
        assertNull(after.getCompletedAt());
    }

    @Test
    void cancelOrphanTerminatesOnlyNonTerminalPipelines(PipelineDao dao) {
        var running = seed(dao, 1L, 1, PipelineStatus.RUNNING);
        var success = seed(dao, 1L, 2, PipelineStatus.SUCCESS);
        var completedAt = Instant.parse("2026-01-01T00:10:00Z");

        assertEquals(1, dao.cancelOrphan(PipelineStub.of(running.getId()), completedAt));

        var after = dao.findById(running.getId());
        assertEquals(PipelineStatus.CANCELED, after.getStatus());
        assertEquals(PipelineDao.ORPHAN_TERMINAL_REVISION, after.getStatusRevision());
        assertEquals(completedAt, after.getCompletedAt());
        assertNull(after.getFailureReason());

        assertEquals(0, dao.cancelOrphan(PipelineStub.of(success.getId()), completedAt));
    }

    @Test
    void failOrphanRecordsTheReason(PipelineDao dao) {
        var po = seed(dao, 1L, 1, PipelineStatus.RUNNING);

        assertEquals(1, dao.failOrphan(
                PipelineStub.of(po.getId()), "runner lost", Instant.parse("2026-01-01T00:10:00Z")));

        var after = dao.findById(po.getId());
        assertEquals(PipelineStatus.FAILED, after.getStatus());
        assertEquals("runner lost", after.getFailureReason());
        assertEquals(PipelineDao.ORPHAN_TERMINAL_REVISION, after.getStatusRevision());
    }

    @Test
    void orphanTerminalRevisionShieldsTheRowFromAnyLaterPatch(PipelineDao dao) {
        var po = seed(dao, 1L, 1, PipelineStatus.RUNNING);
        var stub = PipelineStub.of(po.getId());
        dao.cancelOrphan(stub, Instant.parse("2026-01-01T00:10:00Z"));

        assertFalse(dao.patch(stub, state(PipelineStatus.RUNNING), Long.MAX_VALUE - 1));

        assertEquals(PipelineStatus.CANCELED, dao.findById(po.getId()).getStatus());
    }
}
