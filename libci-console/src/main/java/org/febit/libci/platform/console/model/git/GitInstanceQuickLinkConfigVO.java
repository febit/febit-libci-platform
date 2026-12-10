/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.domain.git.GitInstanceQuickLinkConfig;

import org.jspecify.annotations.Nullable;

public record GitInstanceQuickLinkConfigVO(GitInstanceQuickLinkConfig.@Nullable GiteaBot giteaBot) {
    public static GitInstanceQuickLinkConfigVO of(@Nullable GitInstanceQuickLinkConfig config) {
        return new GitInstanceQuickLinkConfigVO(config == null ? null : config.getGiteaBot());
    }
}
