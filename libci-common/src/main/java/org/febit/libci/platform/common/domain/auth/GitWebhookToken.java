/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.febit.libci.platform.common.security.SecretString;

import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record GitWebhookToken(
        Long repoId,
        @Nullable SecretString token,
        @Nullable Instant tokenExpiresAt
) {
}
