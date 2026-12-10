/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git;

import org.febit.lang.IEnumNameValued;

import org.jspecify.annotations.Nullable;

@lombok.RequiredArgsConstructor
public enum GitInstanceKind implements IEnumNameValued {

    GITEA_CE("gitea"),
    GITEA_CLOUD("gitea"),
    GITEA_ENTERPRISE("gitea"),
    GITHUB("github"),
    GITLAB_CE("gitlab"),
    GITLAB_PREMIUM("gitlab"),
    GITLAB_ULTIMATE("gitlab"),
    OTHERS(null);

    @Nullable
    private final String family;

    public String family() {
        if (family == null) {
            throw new IllegalArgumentException("Unsupported provider for webhook trigger routing: " + this);
        }
        return family;
    }

    public boolean isGitea() {
        return switch (this) {
            case GITEA_CE, GITEA_CLOUD, GITEA_ENTERPRISE -> true;
            case GITHUB, GITLAB_CE, GITLAB_PREMIUM, GITLAB_ULTIMATE, OTHERS -> false;
        };
    }

    public boolean isGitlab() {
        return switch (this) {
            case GITLAB_CE, GITLAB_PREMIUM, GITLAB_ULTIMATE -> true;
            case GITEA_CE, GITEA_CLOUD, GITEA_ENTERPRISE, GITHUB, OTHERS -> false;
        };
    }
}
