/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

@lombok.Getter
@lombok.Setter
@lombok.Builder(
        builderClassName = "Builder"
)
@JsonPropertyOrder({
        "pipelineId",
})
public class PipelineFullStateVO {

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

    @lombok.NonNull
    private List<StageStateVO> stages;
    @lombok.NonNull
    private List<JobStateVO> jobs;
}
