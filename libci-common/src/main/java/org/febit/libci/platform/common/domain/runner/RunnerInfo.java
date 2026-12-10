/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.runner;

import org.febit.boot.validation.EachSize;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.Map;

@lombok.Builder(
        builderClassName = "Builder"
)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record RunnerInfo(
        @Nullable
        @Size(max = 255)
        String name,
        @Nullable
        @Size(max = 255)
        String version,
        @Nullable
        @Size(max = 255)
        String revision,
        @Nullable
        @Size(max = 255)
        String platform,
        @Nullable
        @Size(max = 255)
        String architecture,
        @Nullable
        @Size(max = 255)
        String executor,
        @Nullable
        @Size(max = 255)
        String shell,
        RunnerFeatures features,
        @Nullable @Valid RunnerConfig config,
        @Nullable
        @EachSize(max = 512)
        Map<String, String> labels
) {
}
