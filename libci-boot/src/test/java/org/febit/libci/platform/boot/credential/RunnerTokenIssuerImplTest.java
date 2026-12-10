/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.credential;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.RunnerTokenGenerator;
import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.credential.RunnerCredentialScope;
import org.febit.libci.platform.common.domain.auth.RunnerTokenVO;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialIssuance;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.common.security.SecretString;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RunnerTokenIssuerImplTest {

    private static final Long RUNNER_ID = 5L;
    private static final Instant EXPIRES_AT = Instant.parse("2026-01-01T00:00:00Z");

    @Mock
    private IssuedCredentialRegistry registry;
    @Mock
    private RunnerTokenGenerator tokenGenerator;
    @Mock
    private AuthTokenCodec tokenCodec;

    @InjectMocks
    private RunnerTokenIssuerImpl issuer;

    private void givenIssuedToken(String token) {
        when(registry.nextId()).thenReturn(88L);
        when(tokenGenerator.forRunner(RUNNER_ID, 88L)).thenReturn(RunnerTokenVO.builder()
                .id(RUNNER_ID)
                .token(SecretString.of(token))
                .tokenExpiresAt(EXPIRES_AT)
                .build());
    }

    private IssuedCredentialIssuance recorded() {
        var captor = ArgumentCaptor.forClass(IssuedCredentialIssuance.class);
        verify(registry).supersede(eq(88L), captor.capture());
        return captor.getValue();
    }

    /**
     * The runner generation is recorded through supersede with a subject-derived rotation group.
     * Retiring the old generation is the registry's responsibility, not the issuer's.
     */
    @Test
    void supersedesTheRunnerGeneration() {
        givenIssuedToken("glrt-tok-1");

        issuer.rotate(RUNNER_ID, "runner-5", null);

        InOrder order = inOrder(registry);
        order.verify(registry).nextId();
        order.verify(registry).supersede(eq(88L), any());
        assertEquals("runner:5", recorded().rotationGroup());
    }

    @Test
    void stampsTheSubjectAndExpiryFromTheIssuedToken() {
        givenIssuedToken("glrt-tok-1");

        var token = issuer.rotate(RUNNER_ID, "runner-5", null);

        assertEquals("glrt-tok-1", token.token().reveal());
        var issuance = recorded();
        assertEquals(IssuedCredentialSubjectType.RUNNER, issuance.subjectType());
        assertEquals("5", issuance.subjectId());
        assertEquals(EXPIRES_AT, issuance.expiresAt());
    }

    /**
     * The ledger name is required while a runner may be unnamed.
     */
    @Test
    void labelsAnUnnamedRunnerByItsId() {
        givenIssuedToken("glrt-tok-1");

        issuer.rotate(RUNNER_ID, null, null);

        assertEquals("runner-5", recorded().name());
    }

    @Test
    void labelsABlankRunnerNameByItsId() {
        givenIssuedToken("glrt-tok-1");

        issuer.rotate(RUNNER_ID, "   ", null);

        assertEquals("runner-5", recorded().name());
    }

    @Test
    void computesTheSigningKeyFromTheBareJwt() {
        givenIssuedToken("glrt-tok-1");
        when(tokenCodec.signingKeyIdOf(SecretString.of("tok-1"))).thenReturn("es1");

        issuer.rotate(RUNNER_ID, "runner-5", null);

        assertEquals("es1", recorded().signingKeyId());
    }

    @Test
    void stampsTheScopeOnTheLedgerRow() {
        givenIssuedToken("glrt-tok-1");

        issuer.rotate(RUNNER_ID, "runner-5", new RunnerCredentialScope(IssuedCredentialScope.PROJECT, "42"));

        var issuance = recorded();
        assertEquals(IssuedCredentialScope.PROJECT, issuance.scopeType());
        assertEquals("42", issuance.scopeId());
    }

    @Test
    void leavesTheScopeEmptyForASystemRunner() {
        givenIssuedToken("glrt-tok-1");

        issuer.rotate(RUNNER_ID, "runner-5", null);

        var issuance = recorded();
        assertNull(issuance.scopeType());
        assertNull(issuance.scopeId());
    }
}
