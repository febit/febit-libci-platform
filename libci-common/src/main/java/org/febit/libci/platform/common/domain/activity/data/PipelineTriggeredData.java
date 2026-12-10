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

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record PipelineTriggeredData(
        @lombok.NonNull String pipelineName,
        long pipelineIid,
        @lombok.NonNull String branch,
        @lombok.NonNull String trigger
) implements ProjectActivityData {

    @Override
    public ProjectActivityType type() {
        return ProjectActivityType.PIPELINE_TRIGGERED;
    }

    public static class Builder implements ProjectActivityDataBuilder {
    }
}
