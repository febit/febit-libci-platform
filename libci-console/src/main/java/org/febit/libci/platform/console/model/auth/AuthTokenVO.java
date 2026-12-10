/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.auth;

import org.febit.libci.platform.common.security.SecretString;

import java.time.Instant;

@lombok.Setter
@lombok.Getter
@lombok.Builder(
        builderClassName = "Builder"
)
public class AuthTokenVO {

    @lombok.NonNull
    private SecretString token;

    @lombok.NonNull
    private Instant expireAt;
}
