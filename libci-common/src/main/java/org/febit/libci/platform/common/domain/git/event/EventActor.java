/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git.event;

import lombok.extern.jackson.Jacksonized;

import org.jspecify.annotations.Nullable;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record EventActor(
        @Nullable Long id,
        @Nullable String login,
        @Nullable String name,
        @Nullable String email,
        @Nullable String avatarUrl,
        @Nullable String url
) {
}
