/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.workflow.StageFate;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

public interface StageStateSpec {

    StageStatus status();

    StageFate fate();

    Instant initiatedAt();

    @Nullable
    Instant startedAt();

    @Nullable
    Instant completedAt();

    default boolean isTerminal() {
        return status().isTerminal();
    }
}
