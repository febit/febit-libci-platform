/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.activity.data;

import org.febit.libci.platform.common.activity.ProjectActivityDataBuilder;
import org.febit.libci.platform.common.domain.activity.ProjectActivityData;
import org.febit.libci.platform.common.domain.activity.ProjectActivityType;

import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record PipelineSucceededData(
        @Nullable String pipelineName,
        long pipelineIid,
        @Nullable String branch,
        @Nullable String commit,
        @lombok.NonNull Long du
) implements ProjectActivityData {

    @Override
    public ProjectActivityType type() {
        return ProjectActivityType.PIPELINE_SUCCEEDED;
    }

    public static class Builder implements ProjectActivityDataBuilder {
    }
}
