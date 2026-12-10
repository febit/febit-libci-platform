/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.model.state;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.workflow.contract.state.JobState;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@JsonPropertyOrder({
        "iid",
        "attempt",
        "pipelineId",
})
@lombok.Builder(
        builderClassName = "Builder"
)
public record JobStateEvent(
        Long pipelineId,
        Integer iid,
        Integer stageIid,
        int attempt,
        JobAttemptStatus status,
        @Nullable Long runnerId,
        @Nullable Instant startedAt,
        @Nullable Instant completedAt,
        @Nullable Integer exitCode,
        @Nullable String failureReason,
        Long revision
) implements IStateEvent {

    public static JobStateEvent of(
            @lombok.NonNull JobStub stub,
            @lombok.NonNull JobState state,
            long revision
    ) {
        var result = state.result();
        return JobStateEvent.builder()
                .pipelineId(stub.pipelineId())
                .iid(stub.jobIid())
                .stageIid(stub.stageIid())
                .attempt(state.attempt())
                .status(state.status())
                .runnerId(state.runnerId())
                .startedAt(state.startedAt())
                .completedAt(state.isTerminal() ? state.completedAt() : null)
                .exitCode(state.isTerminal() && result != null ? result.exitCode() : null)
                .failureReason(state.isTerminal() && result != null ? result.failureReason() : null)
                .revision(revision)
                .build();
    }
}
