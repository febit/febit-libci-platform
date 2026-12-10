/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import org.jspecify.annotations.Nullable;

public record GiteaApiError(
        @Nullable String message,
        @Nullable String url
) {
}
