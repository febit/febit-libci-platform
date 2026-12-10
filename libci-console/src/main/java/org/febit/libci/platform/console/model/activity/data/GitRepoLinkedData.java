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
public record GitRepoLinkedData(
        @lombok.NonNull String repoPath,
        @lombok.NonNull String instance
) implements ProjectActivityData {

    @Override
    public ProjectActivityType type() {
        return ProjectActivityType.GIT_REPO_LINKED;
    }

    public static class Builder implements ProjectActivityDataBuilder {
    }
}
