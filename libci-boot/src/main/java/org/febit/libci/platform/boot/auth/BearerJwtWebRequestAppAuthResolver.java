/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth;

import org.febit.boot.util.AuthErrors;
import org.febit.boot.util.Priority;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.WebRequest;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.WebRequestAppAuthResolver;
import org.febit.libci.platform.common.credential.IssuedCredentialChecker;
import org.febit.libci.platform.common.credential.IssuedCredentialUsageRecorder;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

import java.util.Optional;

import static org.febit.libci.platform.common.web.HttpAuthScheme.BEARER_PREFIX;

@Component
@Order(Priority.NORMAL)
@lombok.RequiredArgsConstructor
public class BearerJwtWebRequestAppAuthResolver implements WebRequestAppAuthResolver.StdTokenBased {

    private final AuthTokenCodec tokenCodec;
    private final IssuedCredentialUsageRecorder usage;
    private final IssuedCredentialChecker credentials;

    @Override
    public Optional<AppAuth> resolve(WebRequest request) {
        var token = request.getHeader(HttpHeaders.AUTHORIZATION);
        return resolve(SecretString.ofNullable(token));
    }

    @Override
    public Optional<AppAuth> resolve(@Nullable SecretString token) {
        if (token == null || token.isEmpty()) {
            return Optional.empty();
        }
        // RFC 7235: scheme names are case-insensitive, so the strip must compare the same way.
        if (token.startsWithIgnoreCase(BEARER_PREFIX)) {
            var auth = tokenCodec.parse(token.stripPrefixIgnoreCase(BEARER_PREFIX));
            // Long-lived credentials stay valid until exp: revocation only exists in the ledger.
            usage.record(credentials.requireActive(auth));
            return Optional.of(auth);
        }
        throw AuthErrors.UNSUPPORTED_GRANT_TYPE
                .exception("Unsupported Authorization scheme, only 'Bearer' is supported");
    }
}
