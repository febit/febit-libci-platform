/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.runner;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import jakarta.validation.constraints.Size;

@lombok.Builder(
        builderClassName = "Builder"
)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record RunnerConfig(
        @Size(max = 512) String gpus
) {
}
