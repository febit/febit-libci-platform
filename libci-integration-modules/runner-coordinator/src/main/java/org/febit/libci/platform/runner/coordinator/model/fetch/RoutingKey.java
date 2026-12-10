/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.fetch;

import org.febit.libci.platform.common.domain.runner.RunnerScope;

import org.jspecify.annotations.Nullable;


public record RoutingKey(
        RunnerScope scope,
        @Nullable Object scopeId
) {

    public static RoutingKey system() {
        return new RoutingKey(RunnerScope.SYSTEM, null);
    }

    public static RoutingKey project(long projectId) {
        return new RoutingKey(RunnerScope.PROJECT, projectId);
    }

    public static RoutingKey repo(Long repoId) {
        return new RoutingKey(RunnerScope.GIT_REPO, repoId);
    }
}
