/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.component;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.context.request.WebRequest;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.credential.IssuedCredentialChecker;
import org.febit.libci.platform.common.credential.IssuedCredentialUsageRecorder;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.AuthAttrs;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.runner.coordinator.config.GitlabAuthHeaders;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GitlabTokensWebRequestAppAuthResolverTest {

    @Mock
    private AuthTokenCodec tokenCodec;
    @Mock
    private AppAuth auth;
    @Mock
    private IssuedCredentialUsageRecorder usage;
    @Mock(answer = Answers.CALLS_REAL_METHODS)
    private IssuedCredentialChecker credentials;

    @InjectMocks
    private GitlabTokensWebRequestAppAuthResolver resolver;

    @BeforeEach
    void stubAttrs() {
        lenient().when(auth.attrs())
                .thenReturn(AuthAttrs.builder().credentialId(42L).build());
        lenient().when(credentials.isActive(42L)).thenReturn(true);
    }

    private static WebRequest request(Map<String, String> headers) {
        var request = mock(WebRequest.class);
        when(request.getHeader(anyString())).thenAnswer(invocation -> headers.get(invocation.getArgument(0)));
        return request;
    }

    @Test
    void resolve_emptyWhenNoGitlabHeaderPresent() {
        assertTrue(resolver.resolve(request(Map.of())).isEmpty());
        verifyNoInteractions(tokenCodec);
    }

    @Test
    void resolve_parsesPrivateToken() {
        when(tokenCodec.parse(SecretString.of("tok-1"))).thenReturn(auth);

        var resolved = resolver.resolve(request(Map.of(GitlabAuthHeaders.PRIVATE_TOKEN, "tok-1")));

        assertEquals(auth, resolved.orElseThrow());
        verify(usage).record(42L);
    }

    @Test
    void resolve_parsesJobAndRunnerTokens() {
        when(tokenCodec.parse(SecretString.of("job-tok"))).thenReturn(auth);
        when(tokenCodec.parse(SecretString.of("runner-tok"))).thenReturn(auth);

        assertTrue(resolver.resolve(request(Map.of(GitlabAuthHeaders.JOB_TOKEN, "job-tok"))).isPresent());
        assertTrue(resolver.resolve(request(Map.of(GitlabAuthHeaders.RUNNER_TOKEN, "runner-tok"))).isPresent());
    }

    @Test
    void resolve_parsesWebhookSecretToken() {
        when(tokenCodec.parse(SecretString.of("webhook-jwt"))).thenReturn(auth);

        assertTrue(resolver.resolve(request(Map.of(GitlabAuthHeaders.WEBHOOK_TOKEN, "webhook-jwt"))).isPresent());
    }

    @Test
    void resolve_rejectsARevokedRunnerCredential() {
        var revoked = AppAuthImpl.ofRunner(7L, b -> b.attrs(AuthAttrs.builder().credentialId(42L).build()));
        when(tokenCodec.parse(SecretString.of("revoked"))).thenReturn(revoked);
        when(credentials.isActive(42L)).thenReturn(false);

        assertThrows(BusinessException.class,
                () -> resolver.resolve(request(Map.of(GitlabAuthHeaders.RUNNER_TOKEN, "revoked"))));
        verify(usage, never()).record(any());
    }

    @Test
    void resolve_skipsTheLedgerWhenTheTokenCarriesNoCredential() {
        var jobAuth = AppAuthImpl.ofRunnerJob(7L, b -> {
        });
        when(tokenCodec.parse(SecretString.of("job-tok"))).thenReturn(jobAuth);

        assertTrue(resolver.resolve(request(Map.of(GitlabAuthHeaders.JOB_TOKEN, "job-tok"))).isPresent());
        verify(credentials, never()).isActive(any());
    }

    @Test
    void resolve_skipsEmptyHeaderAndFallsThrough() {
        when(tokenCodec.parse(SecretString.of("job-tok"))).thenReturn(auth);

        var resolved = resolver.resolve(request(Map.of(
                GitlabAuthHeaders.PRIVATE_TOKEN, "",
                GitlabAuthHeaders.JOB_TOKEN, "job-tok"
        )));

        assertEquals(auth, resolved.orElseThrow());
        verify(tokenCodec).parse(SecretString.of("job-tok"));
    }

    @Test
    void resolve_prefersPrivateTokenOverJobToken() {
        when(tokenCodec.parse(SecretString.of("private-tok"))).thenReturn(auth);

        resolver.resolve(request(Map.of(
                GitlabAuthHeaders.JOB_TOKEN, "job-tok",
                GitlabAuthHeaders.PRIVATE_TOKEN, "private-tok"
        )));

        verify(tokenCodec).parse(SecretString.of("private-tok"));
        verify(tokenCodec, never()).parse(SecretString.of("job-tok"));
    }

    @Test
    void resolve_stripsTheGlrtPrefixFromTheRunnerToken() {
        when(tokenCodec.parse(SecretString.of("jwt-body"))).thenReturn(auth);

        var resolved = resolver.resolve(request(Map.of(GitlabAuthHeaders.RUNNER_TOKEN, "glrt-jwt-body")));

        assertEquals(auth, resolved.orElseThrow());
        verify(tokenCodec).parse(SecretString.of("jwt-body"));
        verify(tokenCodec, never()).parse(SecretString.of("glrt-jwt-body"));
    }

    @Test
    void resolve_keepsTheGlrtPrefixOnAJobToken() {
        when(tokenCodec.parse(SecretString.of("glrt-job"))).thenReturn(auth);

        assertTrue(resolver.resolve(request(Map.of(GitlabAuthHeaders.JOB_TOKEN, "glrt-job"))).isPresent());

        verify(tokenCodec).parse(SecretString.of("glrt-job"));
    }

    @Test
    void resolve_keepsTheGlrtPrefixOnAPrivateToken() {
        when(tokenCodec.parse(SecretString.of("glrt-private"))).thenReturn(auth);

        assertTrue(resolver.resolve(request(Map.of(GitlabAuthHeaders.PRIVATE_TOKEN, "glrt-private"))).isPresent());

        verify(tokenCodec).parse(SecretString.of("glrt-private"));
    }
}
