/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;

import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.workflow.StageFate;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Builder(
        toBuilder = true,
        builderClassName = "Builder"
)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StageState(
        StageStatus status,
        StageFate fate,
        Instant initiatedAt,
        @Nullable Instant startedAt,
        @Nullable Instant completedAt
) implements StageStateSpec {

    public static StageState ofWaiting() {
        return builder()
                .status(StageStatus.WAITING)
                .initiatedAt(Instant.now())
                .fate(StageFate.FINE)
                .build();
    }

    @JsonIgnore
    public boolean isTerminal() {
        return status.isTerminal();
    }
}
