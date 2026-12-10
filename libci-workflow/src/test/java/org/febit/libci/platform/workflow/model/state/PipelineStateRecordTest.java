/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.state.PipelineState;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PipelineStateRecordTest {

    private static PipelineStateRecord rec(PipelineStatus status) {
        return new PipelineStateRecord(
                PipelineStub.of(5L), new PipelineState(status, 1, 0, Instant.EPOCH, null, null, null), 9L);
    }

    @Test
    void status_delegatesToValue() {
        assertEquals(PipelineStatus.RUNNING, rec(PipelineStatus.RUNNING).status());
    }

    @Test
    void isRunning() {
        assertTrue(rec(PipelineStatus.RUNNING).isRunning());
        assertFalse(rec(PipelineStatus.CREATED).isRunning());
    }

    @Test
    void isTerminal() {
        assertTrue(rec(PipelineStatus.SUCCESS).isTerminal());
        assertFalse(rec(PipelineStatus.RUNNING).isTerminal());
    }

    @Test
    void currentStage_usesStageIid() {
        assertEquals(0, rec(PipelineStatus.CREATED).currentStage().stageIid());
    }
}
