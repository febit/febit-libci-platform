/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.workflow.StageFate;

import static org.assertj.core.api.Assertions.assertThat;

class StageStateTest {

    @Test
    void ofWaitingStartsFineAndWaiting() {
        var s = StageState.ofWaiting();
        assertThat(s.status()).isEqualTo(StageStatus.WAITING);
        assertThat(s.fate()).isEqualTo(StageFate.FINE);
        assertThat(s.initiatedAt()).isNotNull();
    }

    @Test
    void combineFateKeepsHeavierFate() {
        var fine = StageState.ofWaiting();
        assertThat(fine.combineFate(StageFate.FAIL).fate()).isEqualTo(StageFate.FAIL);
        assertThat(fine.combineFate(StageFate.FINE)).isSameAs(fine);
        assertThat(fine.combineFate(StageFate.FAIL).combineFate(StageFate.FINE).fate())
                .isEqualTo(StageFate.FAIL);
    }

    @Test
    void withStatusSetsStartedOnceAndCompletedWhenTerminal() {
        var s = StageState.ofWaiting();
        var running = s.withStatus(StageStatus.RUNNING);
        assertThat(running.status()).isEqualTo(StageStatus.RUNNING);
        assertThat(running.startedAt()).isNotNull();
        assertThat(running.completedAt()).isNull();

        var success = s.withStatus(StageStatus.SUCCESS);
        assertThat(success.status()).isEqualTo(StageStatus.SUCCESS);
        assertThat(success.completedAt()).isNotNull();
    }
}
