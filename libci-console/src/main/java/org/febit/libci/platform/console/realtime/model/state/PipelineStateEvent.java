/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.model.state;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.state.PipelineState;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Builder(
        builderClassName = "Builder"
)
public record PipelineStateEvent(
        @lombok.NonNull Long pipelineId,
        @lombok.NonNull PipelineStatus status,
        Long revision,
        @Nullable Instant startedAt,
        @Nullable Instant completedAt
) implements IStateEvent {

    public static PipelineStateEvent of(
            @lombok.NonNull PipelineStub stub,
            @lombok.NonNull PipelineState state,
            long revision
    ) {
        return PipelineStateEvent.builder()
                .pipelineId(stub.pipelineId())
                .status(state.status())
                .revision(revision)
                .startedAt(state.startedAt())
                .completedAt(state.completedAt())
                .build();
    }
}
