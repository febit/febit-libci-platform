/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.auth;

import org.springframework.web.context.request.WebRequest;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

import java.util.Optional;

public interface WebRequestAppAuthResolver {

    interface StdTokenBased extends WebRequestAppAuthResolver {

        Optional<AppAuth> resolve(@Nullable SecretString token);
    }

    Optional<AppAuth> resolve(WebRequest request);
}
