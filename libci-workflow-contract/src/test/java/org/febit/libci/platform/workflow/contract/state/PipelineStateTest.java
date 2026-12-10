/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class PipelineStateTest {

    private static PipelineState created() {
        return new PipelineState(PipelineStatus.CREATED, 1, 0, Instant.now(), null, null, null);
    }

    @Test
    void withStatusSetsStartedOnceAndCompletedWhenTerminal() {
        var running = created().withStatus(PipelineStatus.RUNNING);
        assertThat(running.status()).isEqualTo(PipelineStatus.RUNNING);
        assertThat(running.startedAt()).isNotNull();
        assertThat(running.completedAt()).isNull();

        var success = created().withStatus(PipelineStatus.SUCCESS);
        assertThat(success.status()).isEqualTo(PipelineStatus.SUCCESS);
        assertThat(success.completedAt()).isNotNull();
    }

    @Test
    void isTerminalDelegatesToStatus() {
        assertThat(created().isTerminal()).isFalse();
        assertThat(new PipelineState(PipelineStatus.SUCCESS, 1, 0, Instant.now(), null, null, null).isTerminal())
                .isTrue();
    }
}
