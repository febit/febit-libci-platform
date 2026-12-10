/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.activity.data;

import org.febit.libci.platform.common.activity.ProjectActivityDataBuilder;
import org.febit.libci.platform.common.domain.activity.ProjectActivityData;
import org.febit.libci.platform.common.domain.activity.ProjectActivityType;
import org.febit.libci.platform.common.domain.runner.RunnerAccessLevel;

import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record RunnerBoundData(
        @Nullable String runnerName,
        long runnerId,
        @Nullable RunnerAccessLevel accessLevel
) implements ProjectActivityData {

    @Override
    public ProjectActivityType type() {
        return ProjectActivityType.RUNNER_BOUND;
    }

    public static class Builder implements ProjectActivityDataBuilder {
    }
}
