/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.febit.libci.platform.common.security.SecretString;

import java.time.Instant;

@lombok.Builder(
        builderClassName = "Builder"
)
public record BotTokenVO(
        @lombok.NonNull Long id,
        @lombok.NonNull SecretString token,
        @lombok.NonNull Instant tokenExpiresAt
) {
}
