/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.runner;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@lombok.Builder(
        builderClassName = "Builder"
)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record RunnerFeatures(
        Boolean variables,
        Boolean image,
        Boolean services,
        Boolean artifacts,
        Boolean cache,
        Boolean fallbackCacheKeys,
        Boolean shared,
        Boolean uploadMultipleArtifacts,
        Boolean uploadRawArtifacts,
        Boolean session,
        Boolean terminal,
        Boolean refspecs,
        Boolean masking,
        Boolean proxy,
        Boolean rawVariables,
        Boolean artifactsExclude,
        Boolean multiBuildSteps,
        Boolean traceReset,
        Boolean traceChecksum,
        Boolean traceSize,
        Boolean vaultSecrets,
        Boolean cancelable,
        Boolean returnExitCode,
        Boolean serviceVariables,
        Boolean serviceMultipleAliases,
        Boolean imageExecutorOpts,
        Boolean serviceExecutorOpts,
        Boolean cancelGracefully,
        Boolean nativeStepsIntegration,
        Boolean twoPhaseJobCommit,
        Boolean jobInputs
) {
}
