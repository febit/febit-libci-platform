/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.model;

import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class GiteaOAuthAuthorizeVO {

    @Nullable
    private String authorizeUrl;
}
