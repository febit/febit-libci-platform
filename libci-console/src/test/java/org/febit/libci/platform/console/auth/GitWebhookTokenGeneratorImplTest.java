/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.config.InternalTokensProps;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GitWebhookTokenGeneratorImplTest {

    private final AuthTokenCodec tokenCodec = mock(AuthTokenCodec.class);

    @Test
    void forWebhookUsesWebhookExpireWhenConfigured() {
        var props = new InternalTokensProps(600, 120);
        var generator = new GitWebhookTokenGeneratorImpl(tokenCodec, props);
        when(tokenCodec.generate(any(), any())).thenReturn(SecretString.of("tok"));
        Long repoId = 9999L;

        var vo = generator.forWebhook(repoId, 9L, 2, 88L);

        assertEquals(repoId, vo.repoId());
        assertEquals("tok", vo.token().reveal());
        var expire = vo.tokenExpiresAt();
        assertThat(expire).isAfter(Instant.now().plusSeconds(100));
        assertThat(expire).isBefore(Instant.now().plusSeconds(140));
    }

    @Test
    void forWebhookFallsBackToDefaultExpireWhenWebhookUnset() {
        var props = new InternalTokensProps(600, null);
        var generator = new GitWebhookTokenGeneratorImpl(tokenCodec, props);
        when(tokenCodec.generate(any(), any())).thenReturn(SecretString.of("tok"));
        Long repoId = 9999L;

        var vo = generator.forWebhook(repoId, 9L, 2, 88L);

        var expire = vo.tokenExpiresAt();
        assertThat(expire).isAfter(Instant.now().plusSeconds(580));
        assertThat(expire).isBefore(Instant.now().plusSeconds(620));
    }
}
