/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.credential.IssuedCredentialChecker;
import org.febit.libci.platform.common.credential.IssuedCredentialUsageRecorder;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.AuthAttrs;
import org.febit.libci.platform.common.security.SecretString;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BearerJwtWebRequestAppAuthResolverTest {

    @Mock
    private AuthTokenCodec tokenCodec;
    @Mock
    private IssuedCredentialUsageRecorder usage;
    @Mock(answer = Answers.CALLS_REAL_METHODS)
    private IssuedCredentialChecker credentials;

    @InjectMocks
    private BearerJwtWebRequestAppAuthResolver resolver;

    @Test
    void resolve_emptyWithoutToken() {
        assertTrue(resolver.resolve((SecretString) null).isEmpty());
        assertTrue(resolver.resolve(SecretString.of("")).isEmpty());
        verifyNoInteractions(tokenCodec, credentials);
    }

    /**
     * RFC 7235 makes the scheme case-insensitive; a client sending {@code bearer} must not be rejected as unknown.
     */
    @Test
    void resolve_acceptsAnyCaseOfTheScheme() {
        var auth = AppAuthImpl.ofRunnerJob(9L, b -> {
        });
        when(tokenCodec.parse(SecretString.of("jwt"))).thenReturn(auth);

        assertEquals(auth, resolver.resolve(SecretString.of("bearer jwt")).orElseThrow());
        assertEquals(auth, resolver.resolve(SecretString.of("BEARER jwt")).orElseThrow());
    }

    @Test
    void resolve_rejectsUnknownScheme() {
        assertThrows(BusinessException.class, () -> resolver.resolve(SecretString.of("Basic dXNlcjpwYXNz")));
        verifyNoInteractions(tokenCodec);
    }

    @Test
    void resolve_acceptsAnActiveCredential() {
        var auth = AppAuthImpl.ofRunner(7L, b -> b.attrs(AuthAttrs.builder().credentialId(42L).build()));
        when(tokenCodec.parse(SecretString.of("jwt"))).thenReturn(auth);
        when(credentials.isActive(42L)).thenReturn(true);

        assertEquals(auth, resolver.resolve(SecretString.of("Bearer jwt")).orElseThrow());
        verify(usage).record(42L);
    }

    /**
     * The token stays cryptographically valid until exp, a year away: without the ledger read a rotated or revoked
     * runner / bot / webhook credential would keep working on every channel that shares this resolver.
     */
    @Test
    void resolve_rejectsRevokedCredential() {
        var auth = AppAuthImpl.ofRunner(7L, b -> b.attrs(AuthAttrs.builder().credentialId(42L).build()));
        when(tokenCodec.parse(SecretString.of("jwt"))).thenReturn(auth);
        when(credentials.isActive(42L)).thenReturn(false);

        assertThrows(BusinessException.class, () -> resolver.resolve(SecretString.of("Bearer jwt")));
        verify(usage, never()).record(any());
    }

    @Test
    void resolve_skipsTheLedgerForTokensWithoutCredentialId() {
        var auth = AppAuthImpl.ofRunnerJob(9L, b -> {
        });
        when(tokenCodec.parse(SecretString.of("jwt"))).thenReturn(auth);

        assertEquals(auth, resolver.resolve(SecretString.of("Bearer jwt")).orElseThrow());
        verify(credentials, never()).isActive(any());
        verify(usage).record(null);
    }

    @Test
    void resolve_checksWebhookCredentialsToo() {
        var auth = AppAuthImpl.ofGitWebhook(9101L, 3L, 1, 77L);
        when(tokenCodec.parse(SecretString.of("jwt"))).thenReturn(auth);
        when(credentials.isActive(77L)).thenReturn(false);

        assertThrows(BusinessException.class, () -> resolver.resolve(SecretString.of("Bearer jwt")));
    }
}
