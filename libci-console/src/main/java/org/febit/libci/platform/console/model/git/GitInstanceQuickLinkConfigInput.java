/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.domain.git.GitInstanceQuickLinkConfig;

import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class GitInstanceQuickLinkConfigInput {

    @Valid
    private GitInstanceQuickLinkConfig.@Nullable GiteaBot giteaBot;
}
