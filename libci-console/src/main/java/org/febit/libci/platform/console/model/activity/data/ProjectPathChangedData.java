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

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record ProjectPathChangedData(
        @lombok.NonNull String from,
        @lombok.NonNull String to
) implements ProjectActivityData {

    @Override
    public ProjectActivityType type() {
        return ProjectActivityType.PROJECT_PATH_CHANGED;
    }

    public static class Builder implements ProjectActivityDataBuilder {
    }
}
