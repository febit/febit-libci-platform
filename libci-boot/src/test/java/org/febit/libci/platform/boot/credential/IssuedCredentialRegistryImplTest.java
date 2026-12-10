/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.credential;

import org.febit.lang.protocol.BusinessException;
import org.jooq.exception.DataAccessException;
import org.jooq.exception.IntegrityConstraintViolationException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.postgresql.util.PSQLException;
import org.postgresql.util.PSQLState;

import org.febit.libci.platform.boot.credential.repository.IssuedCredentialLedgerDao;
import org.febit.libci.platform.boot.util.IssuedCredentialErrors;
import org.febit.libci.platform.common.credential.IssuedCredentialChecker;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialIssuance;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.jmodel.po.IssuedCredentialPO;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IssuedCredentialRegistryImplTest {

    @Mock
    private IssuedCredentialLedgerDao dao;
    @Mock
    private AppAuth auth;
    @Mock
    private IssuedCredentialChecker checker;

    private IssuedCredentialRegistryImpl registry;

    @BeforeEach
    void setUp() {
        registry = new IssuedCredentialRegistryImpl(dao, checker, auth);
    }

    private static IssuedCredentialIssuance runnerIssuance(String rotationGroup) {
        return IssuedCredentialIssuance.builder()
                .subjectType(IssuedCredentialSubjectType.RUNNER)
                .subjectId("7")
                .rotationGroup(rotationGroup)
                .name("runner-7")
                .expiresAt(Instant.parse("2026-12-01T00:00:00Z"))
                .build();
    }

    private static PSQLException uniqueViolation(String constraint) {
        return new PSQLException(
                "duplicate key value violates unique constraint \"" + constraint + "\"",
                PSQLState.UNIQUE_VIOLATION
        );
    }

    @Test
    void recordMapsAllFieldsWithExplicitId() {
        var expiresAt = Instant.parse("2026-12-01T00:00:00Z");
        when(auth.identifier()).thenReturn("operator-1");

        registry.register(88L, IssuedCredentialIssuance.builder()
                .subjectType(IssuedCredentialSubjectType.ACCOUNT)
                .subjectId("1")
                .scopeType(IssuedCredentialScope.ACCOUNT)
                .scopeId("1")
                .name("ci-pull")
                .expiresAt(expiresAt)
                .signingKeyId("es1")
                .build());

        var captor = ArgumentCaptor.forClass(IssuedCredentialPO.class);
        verify(dao).insert(captor.capture());
        var po = captor.getValue();
        assertEquals(88L, po.getId());
        assertEquals(IssuedCredentialSubjectType.ACCOUNT, po.getSubjectType());
        assertEquals("1", po.getSubjectId());
        assertEquals(IssuedCredentialScope.ACCOUNT, po.getScopeType());
        assertEquals("1", po.getScopeId());
        assertEquals("ci-pull", po.getName());
        assertEquals(expiresAt, po.getExpiresAt());
        assertEquals("es1", po.getSigningKeyId());
        assertEquals("operator-1", po.getCreatedBy());
        assertNotNull(po.getCreatedAt());
    }

    @Test
    void supersedeRevokesTheGroupBeforeRecordingTheNextGeneration() {
        when(auth.identifier()).thenReturn("operator-1");
        when(dao.findActiveIdsByRotationGroup("runner:7")).thenReturn(List.of(11L, 12L));
        var issuance = IssuedCredentialIssuance.builder()
                .subjectType(IssuedCredentialSubjectType.RUNNER)
                .subjectId("7")
                .rotationGroup("runner:7")
                .name("runner-7")
                .expiresAt(Instant.parse("2026-12-01T00:00:00Z"))
                .build();

        registry.supersede(89L, issuance);

        var inOrder = Mockito.inOrder(dao);
        inOrder.verify(dao).revokeByRotationGroup("runner:7", auth);
        inOrder.verify(dao).insert(ArgumentMatchers.any(IssuedCredentialPO.class));

        verify(checker).invalidate(List.of(11L, 12L));
        var captor = ArgumentCaptor.forClass(IssuedCredentialPO.class);
        verify(dao).insert(captor.capture());
        assertEquals("runner:7", captor.getValue().getRotationGroup());
    }

    @Test
    void registerRejectsARotationGroup() {
        var issuance = IssuedCredentialIssuance.builder()
                .subjectType(IssuedCredentialSubjectType.ACCOUNT)
                .subjectId("1")
                .rotationGroup("account:1")
                .name("ci-pull")
                .expiresAt(Instant.parse("2026-12-01T00:00:00Z"))
                .build();

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> registry.register(90L, issuance));
    }

    @Test
    void supersedeRequiresARotationGroup() {
        var issuance = IssuedCredentialIssuance.builder()
                .subjectType(IssuedCredentialSubjectType.RUNNER)
                .subjectId("7")
                .name("runner-7")
                .expiresAt(Instant.parse("2026-12-01T00:00:00Z"))
                .build();

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> registry.supersede(91L, issuance));
    }

    @Test
    void supersedeRejectsAGroupThatDoesNotMatchTheSubject() {
        var ex = assertThrows(IllegalArgumentException.class,
                () -> registry.supersede(92L, runnerIssuance("runner:8")));

        assertTrue(ex.getMessage().contains("expected runner:7"));
        verifyNoInteractions(dao);
    }

    @Test
    void mapsUniqueInsertFailureToRotationConflict() {
        when(auth.identifier()).thenReturn("operator-1");
        doThrow(new IntegrityConstraintViolationException("duplicate key",
                uniqueViolation("uk_issued_credential_rotation_group")))
                .when(dao).insert(any(IssuedCredentialPO.class));

        var ex = assertThrows(BusinessException.class,
                () -> registry.supersede(93L, runnerIssuance("runner:7")));

        assertEquals(409, ex.getStatus());
        assertEquals(IssuedCredentialErrors.ISSUED_CREDENTIAL_ROTATION_CONFLICT.name(), ex.getCode());
        assertTrue(ex.getMessage().contains("Concurrent credential rotation"));
    }

    @Test
    void propagatesOtherUniqueConstraintFailures() {
        when(auth.identifier()).thenReturn("operator-1");
        var failure = new IntegrityConstraintViolationException("duplicate key", uniqueViolation("some_other_index"));
        doThrow(failure).when(dao).insert(any(IssuedCredentialPO.class));

        var ex = assertThrows(DataAccessException.class,
                () -> registry.supersede(95L, runnerIssuance("runner:7")));

        assertSame(failure, ex);
    }

    @Test
    void propagatesOtherInsertFailures() {
        when(auth.identifier()).thenReturn("operator-1");
        var failure = new DataAccessException("insert failed");
        doThrow(failure).when(dao).insert(any(IssuedCredentialPO.class));

        var ex = assertThrows(DataAccessException.class,
                () -> registry.supersede(94L, runnerIssuance("runner:7")));

        assertSame(failure, ex);
    }

    @Test
    void revokeDelegatesAndReportsWhetherItTookEffect() {
        when(dao.revoke(7L, auth)).thenReturn(1);

        assertTrue(registry.revoke(7L));
        verify(checker).invalidate(List.of(7L));
    }

    @Test
    void revokeByScopeDelegatesAndReportsAffectedRows() {
        when(dao.findActiveIdsByScope(IssuedCredentialScope.PROJECT, "42")).thenReturn(List.of(3L, 4L, 5L));
        when(dao.revokeByScope(IssuedCredentialScope.PROJECT, "42", auth)).thenReturn(3);

        assertEquals(3, registry.revokeByScope(IssuedCredentialScope.PROJECT, "42"));
        verify(checker).invalidate(List.of(3L, 4L, 5L));
    }

    @Test
    void revokeBySubjectReturnsAffectedRows() {
        when(dao.findActiveIdsBySubject(IssuedCredentialSubjectType.RUNNER, "7")).thenReturn(List.of(7L, 8L));
        when(dao.revokeBySubject(IssuedCredentialSubjectType.RUNNER, "7", auth)).thenReturn(2);

        assertEquals(2, registry.revokeBySubject(IssuedCredentialSubjectType.RUNNER, "7"));
        verify(checker).invalidate(List.of(7L, 8L));
    }
}
