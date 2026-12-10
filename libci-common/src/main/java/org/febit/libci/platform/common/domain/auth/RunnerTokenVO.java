/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

@lombok.Builder(
        builderClassName = "Builder"
)
public record RunnerTokenVO(
        @lombok.NonNull Long id,
        @lombok.NonNull SecretString token,
        @lombok.NonNull Instant tokenExpiresAt,
        @Nullable UUID jobAttemptId,
        @Nullable Instant tokenObtainedAt
) {
}
