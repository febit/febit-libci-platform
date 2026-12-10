/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.artifact;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;

import org.jspecify.annotations.Nullable;

@lombok.Builder(
        builderClassName = "Builder"
)
public record ArtifactMetadata(
        long size,
        JobAttemptStub attempt,
        @Nullable String filename,
        @Nullable String checksum,
        @Nullable String expireIn,
        @Nullable String format,
        @Nullable String type
) {
}
