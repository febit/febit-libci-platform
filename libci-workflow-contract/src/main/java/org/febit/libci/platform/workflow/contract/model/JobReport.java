/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Builder(
        builderClassName = "Builder"
)
public record JobReport(
        @lombok.NonNull JobAttemptStub stub,
        @lombok.NonNull JobAttemptStatus status,
        @lombok.NonNull Instant completedAt,
        @Nullable RunnerStub runner,
        @Nullable String failureReason,
        @Nullable Integer exitCode,
        @Nullable String traceChecksum,
        @Nullable Long traceSizeBytes
) {
}
