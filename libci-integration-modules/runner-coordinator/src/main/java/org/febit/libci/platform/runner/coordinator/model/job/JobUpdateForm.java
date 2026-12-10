/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.job;

import com.fasterxml.jackson.annotation.JsonValue;
import org.febit.lang.Valued;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.runner.RunnerInfo;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.SecretSize;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Builder(
        builderClassName = "Builder"
)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record JobUpdateForm(
        @Nullable
        @Valid
        RunnerInfo info,
        @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
        @SecretSize(max = FieldLimits.MAX_AUTH_TOKEN_LENGTH)
        @Nullable SecretString token,
        @Nullable JobState state,
        @Nullable @Size(max = 1000) String failureReason,
        @Nullable @Valid TraceOutput output,
        @Nullable Integer exitCode
) {

    public static final TraceOutput EMPTY_TRACE_OUTPUT = TraceOutput.builder().build();

    @lombok.Getter
    @lombok.RequiredArgsConstructor
    public enum JobState implements Valued<String> {

        PENDING("pending", JobAttemptStatus.SCHEDULED),
        RUNNING("running", JobAttemptStatus.RUNNING),
        CANCELING("canceling", JobAttemptStatus.CANCELING),
        FAILED("failed", JobAttemptStatus.FAILED),
        SUCCESS("success", JobAttemptStatus.SUCCESS),
        CANCELED("canceled", JobAttemptStatus.CANCELED);

        @JsonValue
        private final String value;
        private final JobAttemptStatus status;
    }

    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record TraceOutput(
            @Nullable
            @Size(max = 64)
            String checksum,
            @Nullable Long bytesize
    ) {
    }
}
