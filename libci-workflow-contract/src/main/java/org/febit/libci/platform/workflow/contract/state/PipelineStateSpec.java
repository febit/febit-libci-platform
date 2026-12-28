/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

public interface PipelineStateSpec {

    PipelineStatus status();

    int stageCount();

    int stageIid();

    Instant initiatedAt();

    @Nullable
    Instant startedAt();

    @Nullable
    Instant completedAt();

    @Nullable
    String canceledBy();

    default boolean isTerminal() {
        return status().isTerminal();
    }
}
