/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.auth;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

public interface AuthTokenCodec {

    SecretString generate(AppAuth auth, Instant expireAt);

    AppAuth parse(SecretString token);

    @Nullable
    String signingKeyIdOf(SecretString token);
}
