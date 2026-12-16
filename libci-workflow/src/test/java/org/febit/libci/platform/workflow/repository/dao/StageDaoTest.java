/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.jmodel.po.StagePO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;
import org.febit.libci.platform.workflow.contract.state.StageState;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class StageDaoTest {

    private static StagePO seed(StageDao dao, long pipelineId, int stageIid, StageStatus status) {
        return SeedData.insertOne(dao, """
                {"projectId": 1, "pipelineId": %d, "stageIid": %d, "name": "stage-%d", "status": "%s"}
                """.formatted(pipelineId, stageIid, stageIid, status.getValue()));
    }

    private static StageState state(StageStatus status) {
        var now = Instant.now();
        return StageState.ofWaiting().toBuilder()
                .status(status)
                .startedAt(now)
                .completedAt(status.isTerminal() ? now : null)
                .build();
    }

    @Test
    void patchWritesTheTimestampsCarriedByTheState(StageDao dao) {
        var startedAt = Instant.parse("2026-01-01T00:00:00Z");
        var completedAt = Instant.parse("2026-01-01T00:30:00Z");
        var po = seed(dao, 10L, 1, StageStatus.WAITING);
        var stub = StageStub.of(PipelineStub.of(10L), 1);

        assertTrue(dao.patch(stub, StageState.builder()
                .status(StageStatus.RUNNING)
                .startedAt(startedAt)
                .build(), 1));
        assertEquals(startedAt, dao.findById(po.getId()).getStartedAt());

        assertTrue(dao.patch(stub, StageState.builder()
                .status(StageStatus.SUCCESS)
                .startedAt(startedAt)
                .completedAt(completedAt)
                .build(), 2));

        var row = dao.findById(po.getId());
        assertEquals(startedAt, row.getStartedAt());
        assertEquals(completedAt, row.getCompletedAt());
    }

    @Test
    void patchLeavesTimestampsAloneWhenTheStateCarriesNone(StageDao dao) {
        var startedAt = Instant.parse("2026-01-01T00:00:00Z");
        seed(dao, 10L, 1, StageStatus.RUNNING);
        var stub = StageStub.of(PipelineStub.of(10L), 1);

        assertTrue(dao.patch(stub, StageState.builder()
                .status(StageStatus.RUNNING)
                .startedAt(startedAt)
                .build(), 5L));
        assertTrue(dao.patch(stub, StageState.builder()
                .status(StageStatus.RUNNING)
                .build(), 6L));

        assertEquals(startedAt, dao.listBy(PipelineStub.of(10L)).getFirst().getStartedAt());
    }

    @Test
    void listByPipelineReturnsEveryStageOfThatPipeline(StageDao dao) {
        seed(dao, 10L, 1, StageStatus.SUCCESS);
        seed(dao, 10L, 2, StageStatus.RUNNING);
        seed(dao, 20L, 1, StageStatus.WAITING);

        assertThat(dao.listBy(PipelineStub.of(10L)))
                .extracting(StagePO::getStageIid)
                .containsExactlyInAnyOrder(1, 2);
        assertThat(dao.listBy(PipelineStub.of(99L))).isEmpty();
    }

    @Test
    void cancelUnfinishedTouchesOnlyRunningAndCancelingStages(StageDao dao) {
        var waiting = seed(dao, 10L, 1, StageStatus.WAITING);
        var running = seed(dao, 10L, 2, StageStatus.RUNNING);
        var canceling = seed(dao, 10L, 3, StageStatus.CANCELING);
        var success = seed(dao, 10L, 4, StageStatus.SUCCESS);
        var completedAt = Instant.parse("2026-01-01T00:10:00Z");

        assertEquals(2, dao.cancelUnfinished(PipelineStub.of(10L), completedAt));

        assertUnfinishedKind(dao, waiting, StageStatus.WAITING, false, completedAt);
        assertUnfinishedKind(dao, running, StageStatus.CANCELED, true, completedAt);
        assertUnfinishedKind(dao, canceling, StageStatus.CANCELED, true, completedAt);
        assertUnfinishedKind(dao, success, StageStatus.SUCCESS, false, completedAt);
    }

    @Test
    void failUnfinishedTouchesOnlyRunningAndCancelingStages(StageDao dao) {
        var running = seed(dao, 10L, 1, StageStatus.RUNNING);
        var success = seed(dao, 10L, 2, StageStatus.SUCCESS);
        var completedAt = Instant.parse("2026-01-01T00:10:00Z");

        assertEquals(1, dao.failUnfinished(PipelineStub.of(10L), completedAt));

        assertUnfinishedKind(dao, running, StageStatus.FAILED, true, completedAt);
        assertUnfinishedKind(dao, success, StageStatus.SUCCESS, false, completedAt);
    }

    private static void assertUnfinishedKind(
            StageDao dao, StagePO po, StageStatus expected, boolean terminated, Instant completedAt) {
        var after = dao.findById(po.getId());
        assertEquals(expected, after.getStatus());
        if (terminated) {
            assertEquals(PipelineDao.ORPHAN_TERMINAL_REVISION, after.getStatusRevision());
            assertEquals(completedAt, after.getCompletedAt());
        } else {
            assertEquals(0L, after.getStatusRevision());
            assertNull(after.getCompletedAt());
        }
    }

    @Test
    void skipNotStartedTouchesOnlyWaitingStages(StageDao dao) {
        var waiting = seed(dao, 10L, 1, StageStatus.WAITING);
        var running = seed(dao, 10L, 2, StageStatus.RUNNING);
        var success = seed(dao, 10L, 3, StageStatus.SUCCESS);
        var completedAt = Instant.parse("2026-01-01T00:10:00Z");

        assertEquals(1, dao.skipNotStarted(PipelineStub.of(10L), completedAt));

        assertUnfinishedKind(dao, waiting, StageStatus.SKIPPED, true, completedAt);
        assertUnfinishedKind(dao, running, StageStatus.RUNNING, false, completedAt);
        assertUnfinishedKind(dao, success, StageStatus.SUCCESS, false, completedAt);
    }

    @Test
    void orphanTerminationIsScopedToTheGivenPipeline(StageDao dao) {
        var mine = seed(dao, 10L, 1, StageStatus.RUNNING);
        var foreign = seed(dao, 20L, 1, StageStatus.RUNNING);

        assertEquals(1, dao.cancelUnfinished(PipelineStub.of(10L), Instant.now()));

        assertEquals(StageStatus.CANCELED, dao.findById(mine.getId()).getStatus());
        assertEquals(StageStatus.RUNNING, dao.findById(foreign.getId()).getStatus());
    }

    @Test
    void patchStampsStartedOnRunningAndCompletedOnTerminal(StageDao dao) {
        var po = seed(dao, 10L, 1, StageStatus.WAITING);
        var stub = StageStub.of(PipelineStub.of(10L), 1);

        assertTrue(dao.patch(stub, state(StageStatus.RUNNING), 1));
        var running = dao.findById(po.getId());
        assertEquals(StageStatus.RUNNING, running.getStatus());
        assertNotNull(running.getStartedAt());
        assertNull(running.getCompletedAt());

        assertTrue(dao.patch(stub, state(StageStatus.SUCCESS), 2));
        var success = dao.findById(po.getId());
        assertEquals(StageStatus.SUCCESS, success.getStatus());
        assertNotNull(success.getCompletedAt());
    }

    @Test
    void patchOnWaitingLeavesBothTimestampsEmpty(StageDao dao) {
        var po = seed(dao, 10L, 1, StageStatus.WAITING);

        assertTrue(dao.patch(StageStub.of(PipelineStub.of(10L), 1), state(StageStatus.WAITING), 1));

        var after = dao.findById(po.getId());
        assertNull(after.getStartedAt());
        assertNull(after.getCompletedAt());
    }

    @Test
    void patchOnStaleRevisionOrUnknownStageReportsNothingWritten(StageDao dao) {
        var po = seed(dao, 10L, 1, StageStatus.RUNNING);
        var stub = StageStub.of(PipelineStub.of(10L), 1);
        dao.patch(stub, state(StageStatus.SUCCESS), 3);

        assertFalse(dao.patch(stub, state(StageStatus.FAILED), 3));
        assertFalse(dao.patch(StageStub.of(PipelineStub.of(10L), 9), state(StageStatus.FAILED), 4));

        assertEquals(StageStatus.SUCCESS, dao.findById(po.getId()).getStatus());
    }

    @Test
    void patchIsScopedToPipelineAndStageIid(StageDao dao) {
        var po = seed(dao, 10L, 1, StageStatus.RUNNING);

        assertFalse(dao.patch(StageStub.of(PipelineStub.of(20L), 1), state(StageStatus.SUCCESS), 1));

        assertEquals(StageStatus.RUNNING, dao.findById(po.getId()).getStatus());
    }
}
