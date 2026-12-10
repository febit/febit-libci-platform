/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitlab;

import org.febit.libci.platform.common.domain.git.event.RepoVisibility;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

@UtilityClass
public class GitLabVisibility {

    private static final int PRIVATE = 0;
    private static final int INTERNAL = 10;
    private static final int PUBLIC = 20;

    public static @Nullable RepoVisibility visibilityOf(@Nullable Integer level) {
        if (level == null) {
            return null;
        }
        return switch (level) {
            case PRIVATE -> RepoVisibility.PRIVATE;
            case INTERNAL -> RepoVisibility.INTERNAL;
            case PUBLIC -> RepoVisibility.PUBLIC;
            default -> null;
        };
    }
}
