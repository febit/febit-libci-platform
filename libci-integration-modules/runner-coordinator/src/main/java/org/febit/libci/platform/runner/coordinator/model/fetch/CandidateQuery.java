/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.fetch;

import org.febit.libci.platform.common.domain.runner.RunnerScope;

import org.jspecify.annotations.Nullable;


@lombok.Builder(
        builderClassName = "Builder"
)
public record CandidateQuery(
        RunnerScope scope,
        @Nullable Long projectId,
        @Nullable Long gitRepoId,
        boolean refProtected,
        boolean runUntagged,
        @Nullable Integer timeoutMaxSec,
        int limit
) {
}
