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
public record SettingChangedData(
        @lombok.NonNull String scope,
        @lombok.NonNull String category,
        @lombok.NonNull String setting,
        @Nullable String from,
        @Nullable String to
) implements ProjectActivityData {

    @Override
    public ProjectActivityType type() {
        return ProjectActivityType.SETTING_CHANGED;
    }

    public static class Builder implements ProjectActivityDataBuilder {
    }
}
