/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.component;

import org.febit.boot.util.Priority;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.WebRequest;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.RunnerTokenPrefix;
import org.febit.libci.platform.common.auth.WebRequestAppAuthResolver;
import org.febit.libci.platform.common.credential.IssuedCredentialChecker;
import org.febit.libci.platform.common.credential.IssuedCredentialUsageRecorder;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.runner.coordinator.config.GitlabAuthHeaders;

import java.util.Optional;

@Component
@Order(Priority.LOW)
@lombok.RequiredArgsConstructor
public class GitlabTokensWebRequestAppAuthResolver implements WebRequestAppAuthResolver {

    private final AuthTokenCodec tokenCodec;
    private final IssuedCredentialUsageRecorder usage;
    private final IssuedCredentialChecker credentials;

    @Override
    public Optional<AppAuth> resolve(WebRequest request) {
        for (var header : GitlabAuthHeaders.TOKENS) {
            var token = request.getHeader(header);
            if (token == null || token.isEmpty()) {
                continue;
            }
            var secret = SecretString.of(token);
            if (GitlabAuthHeaders.RUNNER_TOKEN.equals(header)) {
                secret = secret.stripPrefix(RunnerTokenPrefix.PREFIX);
            }
            var auth = tokenCodec.parse(secret);
            // Runner tokens carry a ledger id: revocation and expiry are only visible there, never in the JWT.
            usage.record(credentials.requireActive(auth));
            return Optional.of(auth);
        }
        return Optional.empty();
    }
}
