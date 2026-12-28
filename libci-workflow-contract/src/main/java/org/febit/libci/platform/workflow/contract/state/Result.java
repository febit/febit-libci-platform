/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.jspecify.annotations.Nullable;

@lombok.Builder(
        builderClassName = "Builder"
)
public record Result(
        boolean failureAllowed,
        boolean shouldRetry,
        @Nullable Integer exitCode,
        @Nullable String failureReason,
        @Nullable String checksum,
        @Nullable Long sizeBytes
) {

    public static Result of(
            boolean failureAllowed,
            boolean shouldRetry,
            @Nullable Integer exitCode,
            @Nullable String failureReason,
            @Nullable String checksum,
            @Nullable Long sizeBytes
    ) {
        return new Result(failureAllowed, shouldRetry, exitCode, failureReason, checksum, sizeBytes);
    }

    public static Result ofReason(@Nullable String reason) {
        return Result.builder()
                .failureAllowed(false)
                .shouldRetry(false)
                .failureReason(reason)
                .build();
    }
}
