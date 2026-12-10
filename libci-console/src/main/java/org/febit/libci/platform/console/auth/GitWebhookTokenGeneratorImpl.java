/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.GitWebhookTokenGenerator;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.GitWebhookToken;
import org.febit.libci.platform.console.config.InternalTokensProps;

import org.jspecify.annotations.NonNull;

import java.time.Instant;
import java.util.Objects;

@Component
@lombok.RequiredArgsConstructor
public class GitWebhookTokenGeneratorImpl implements GitWebhookTokenGenerator {

    private final AuthTokenCodec tokenCodec;
    private final InternalTokensProps props;

    @Override
    public GitWebhookToken forWebhook(
            @NonNull Long repoId, @NonNull Long webhookId, int webhookVersion, @NonNull Long credentialId) {
        Objects.requireNonNull(repoId, "gitRepoId");
        Objects.requireNonNull(webhookId, "webhookId");
        Objects.requireNonNull(credentialId, "credentialId");
        var expireSeconds = props.webhookExpireSeconds() != null
                ? props.webhookExpireSeconds()
                : props.expireSeconds();
        var expireAt = Instant.now().plusSeconds(expireSeconds);
        var authed = AppAuthImpl.ofGitWebhook(repoId, webhookId, webhookVersion, credentialId);
        return new GitWebhookToken(
                repoId,
                tokenCodec.generate(authed, expireAt),
                expireAt
        );
    }
}
