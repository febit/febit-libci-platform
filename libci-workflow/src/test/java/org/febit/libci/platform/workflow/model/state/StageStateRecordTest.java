/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.contract.state.StageState;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StageStateRecordTest {

    private static StageStateRecord rec(StageStatus status) {
        return new StageStateRecord(
                StageStub.of(PipelineStub.of(1L), 1),
                new StageState(status, null, Instant.EPOCH, null, null), 9L);
    }

    @Test
    void status_delegatesToValue() {
        assertEquals(StageStatus.RUNNING, rec(StageStatus.RUNNING).status());
    }

    @Test
    void isTerminal() {
        assertTrue(rec(StageStatus.SUCCESS).isTerminal());
        assertFalse(rec(StageStatus.WAITING).isTerminal());
    }
}
