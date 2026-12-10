/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.febit.boot.util.AuthErrors;
import org.febit.boot.util.Priority;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.WebRequest;

import org.febit.libci.platform.common.auth.WebRequestAppAuthResolver;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.repository.AccountRepo;

import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Local-only backdoor: honors {@code Authorization: Fake <username>} without verifying credentials.
 * it must never be enabled in any non-local / production profile. Do not "harden" this into a general login path.
 */
@Component
@Order(Priority.HIGH)
@Profile("local")
@ConditionalOnProperty(name = "app.fake-auth.enabled", havingValue = "true", matchIfMissing = false)
@lombok.RequiredArgsConstructor
public class FakeWebRequestAppAuthResolver implements WebRequestAppAuthResolver.StdTokenBased {

    private static final String PREFIX_FAKE = "Fake ";

    private final AccountRepo accountRepo;

    @Override
    public Optional<AppAuth> resolve(WebRequest request) {
        var token = request.getHeader(HttpHeaders.AUTHORIZATION);
        return resolve(SecretString.ofNullable(token));
    }

    @Override
    public Optional<AppAuth> resolve(@Nullable SecretString token) {
        if (token == null
                || !token.startsWith(PREFIX_FAKE)
        ) {
            return Optional.empty();
        }
        var username = token.stripPrefix(PREFIX_FAKE).reveal();
        var account = accountRepo.findValidByUsername(username);
        if (account == null) {
            throw AuthErrors.UNAUTHORIZED
                    .exception("Invalid account: {0}", username);
        }
        return Optional.of(
                AppAuthImpl.of(account)
        );
    }
}
