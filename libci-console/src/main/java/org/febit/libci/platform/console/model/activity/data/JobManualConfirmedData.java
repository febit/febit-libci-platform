/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.activity.data;

import org.febit.libci.platform.common.activity.ProjectActivityDataBuilder;
import org.febit.libci.platform.common.domain.activity.ProjectActivityData;
import org.febit.libci.platform.common.domain.activity.ProjectActivityType;

import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record JobManualConfirmedData(
        @lombok.NonNull String jobName,
        @Nullable Integer jobIid,
        @Nullable Integer pipelineIid,
        @Nullable String stage
) implements ProjectActivityData {

    @Override
    public ProjectActivityType type() {
        return ProjectActivityType.JOB_MANUAL_CONFIRMED;
    }

    public static class Builder implements ProjectActivityDataBuilder {
    }
}
