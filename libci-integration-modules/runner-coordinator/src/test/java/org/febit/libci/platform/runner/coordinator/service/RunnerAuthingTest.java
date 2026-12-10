/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.credential.IssuedCredentialChecker;
import org.febit.libci.platform.common.credential.IssuedCredentialUsageRecorder;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.AuthAttrs;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.security.SecretString;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RunnerAuthingTest {

    private static final long RUNNER_ID = 9L;

    @Mock
    private AppAuth auth;
    @Mock
    private AuthTokenCodec tokenCodec;
    @Mock(answer = Answers.CALLS_REAL_METHODS)
    private IssuedCredentialChecker credentials;
    @Mock
    private IssuedCredentialUsageRecorder usage;

    @InjectMocks
    private RunnerAuthing authing;

    private void authAs(SubjectKind kind, long sid) {
        when(auth.kind()).thenReturn(kind);
        when(auth.sid()).thenReturn(sid);
    }

    @Test
    void verify_returnsRunnerStubForRunnerSubject() {
        authAs(SubjectKind.RUNNER, RUNNER_ID);

        assertEquals(RUNNER_ID, authing.verify().id());
    }

    @Test
    void verify_rejectsNonRunnerSubject() {
        when(auth.kind()).thenReturn(SubjectKind.USER);

        var ex = assertThrows(RuntimeException.class, () -> authing.verify());

        assertThat(ex).hasMessageContaining("Not a runner auth subject");
    }

    /**
     * The runner-job subject is its own permission code, so the annotation is the first fence and this kind check the
     * second: either alone would leave {@code jobs/request}, token reset and unregister open to a leaked job token.
     */
    @Test
    void verify_rejectsRunnerJobSubject() {
        when(auth.kind()).thenReturn(SubjectKind.RUNNER_JOB);

        var ex = assertThrows(RuntimeException.class, () -> authing.verify());

        assertThat(ex).hasMessageContaining("Not a runner auth subject");
    }

    @Test
    void compareWithToken_acceptsMatchingRunner() {
        authAs(SubjectKind.RUNNER, RUNNER_ID);
        var tokenAuth = mock(AppAuth.class);
        when(tokenAuth.kind()).thenReturn(SubjectKind.RUNNER);
        when(tokenAuth.sid()).thenReturn(RUNNER_ID);
        when(tokenCodec.parse(SecretString.of("tok"))).thenReturn(tokenAuth);

        assertEquals(RUNNER_ID, authing.compareWithToken(SecretString.of("tok")).id());
    }

    @Test
    void compareWithToken_rejectsRunnerMismatch() {
        authAs(SubjectKind.RUNNER, RUNNER_ID);
        var tokenAuth = mock(AppAuth.class);
        when(tokenAuth.kind()).thenReturn(SubjectKind.RUNNER);
        when(tokenAuth.sid()).thenReturn(99L);
        when(tokenCodec.parse(SecretString.of("tok"))).thenReturn(tokenAuth);

        var ex = assertThrows(RuntimeException.class, () -> authing.compareWithToken(SecretString.of("tok")));

        assertThat(ex).hasMessageContaining("runner id mismatch");
    }

    @Test
    void compareWithToken_rejectsMissingToken() {
        authAs(SubjectKind.RUNNER, RUNNER_ID);

        assertThat(assertThrows(RuntimeException.class, () -> authing.compareWithToken(null)))
                .hasMessageContaining("Token is required");
        assertThat(assertThrows(RuntimeException.class, () -> authing.compareWithToken(SecretString.of(""))))
                .hasMessageContaining("Token is required");
    }

    @Test
    void compareWithToken_rejectsTokenOfNonRunnerSubject() {
        authAs(SubjectKind.RUNNER, RUNNER_ID);
        var tokenAuth = mock(AppAuth.class);
        when(tokenAuth.kind()).thenReturn(SubjectKind.RUNNER_JOB);
        when(tokenCodec.parse(SecretString.of("tok"))).thenReturn(tokenAuth);

        assertThrows(RuntimeException.class, () -> authing.compareWithToken(SecretString.of("tok")));
    }

    @Test
    void verifyToken_rejectsRevokedCredential() {
        var tokenAuth = AppAuthImpl.ofRunner(RUNNER_ID,
                b -> b.attrs(AuthAttrs.builder().credentialId(123L).build()));
        when(tokenCodec.parse(SecretString.of("tok"))).thenReturn(tokenAuth);
        when(credentials.isActive(123L)).thenReturn(false);

        var ex = assertThrows(RuntimeException.class, () -> authing.verifyToken(SecretString.of("tok")));

        assertThat(ex).hasMessageContaining("Token credential is no longer active");
    }

    @Test
    void verifyToken_stripsTheGlrtPrefixBeforeParsing() {
        var tokenAuth = AppAuthImpl.ofRunner(RUNNER_ID,
                b -> b.attrs(AuthAttrs.builder().credentialId(123L).build()));
        when(tokenCodec.parse(SecretString.of("jwt-body"))).thenReturn(tokenAuth);
        when(credentials.isActive(123L)).thenReturn(true);

        assertEquals(RUNNER_ID, authing.verifyToken(SecretString.of("glrt-jwt-body")).id());
        verify(tokenCodec).parse(SecretString.of("jwt-body"));
        verify(usage).record(123L);
    }
}
