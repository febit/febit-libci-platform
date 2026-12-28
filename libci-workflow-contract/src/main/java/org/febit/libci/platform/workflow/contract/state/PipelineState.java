/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Builder(
        toBuilder = true,
        builderClassName = "Builder"
)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PipelineState(
        PipelineStatus status,
        int stageCount,
        int stageIid,
        Instant initiatedAt,
        @Nullable Instant startedAt,
        @Nullable Instant completedAt,
        @Nullable String canceledBy
) implements PipelineStateSpec {

    @JsonIgnore
    public boolean isTerminal() {
        return status.isTerminal();
    }
}
