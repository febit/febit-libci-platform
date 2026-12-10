/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.state.PipelineState;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@lombok.Builder(
        builderClassName = "Builder"
)
@JsonPropertyOrder({
        "pipelineId",
})
public class PipelineStateVO {

    @lombok.NonNull
    private Long pipelineId;
    @lombok.NonNull
    private PipelineStatus status;
    private int stageCount;
    private int stageIid;
    @Nullable
    private Instant initiatedAt;
    @Nullable
    private Instant startedAt;
    @Nullable
    private Instant completedAt;
    private Long revision;

    public static PipelineStateVO of(PipelineStub stub, PipelineState state, long revision) {
        return PipelineStateVO.builder()
                .pipelineId(stub.pipelineId())
                .status(state.status())
                .stageCount(state.stageCount())
                .stageIid(state.stageIid())
                .initiatedAt(state.initiatedAt())
                .startedAt(state.startedAt())
                .completedAt(state.completedAt())
                .revision(revision)
                .build();
    }
}
