/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.model.state;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.contract.state.StageState;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@JsonPropertyOrder({
        "iid",
})
@lombok.Builder(
        builderClassName = "Builder"
)
public record StageStateEvent(
        Long pipelineId,
        Integer iid,
        StageStatus status,
        @Nullable Instant startedAt,
        @Nullable Instant completedAt,
        Long revision
) implements IStateEvent {

    public static StageStateEvent of(
            @lombok.NonNull StageStub stub,
            @lombok.NonNull StageState state,
            long revision
    ) {
        return StageStateEvent.builder()
                .pipelineId(stub.pipelineId())
                .iid(stub.stageIid())
                .status(state.status())
                .startedAt(state.startedAt())
                .completedAt(state.completedAt())
                .revision(revision)
                .build();
    }
}
