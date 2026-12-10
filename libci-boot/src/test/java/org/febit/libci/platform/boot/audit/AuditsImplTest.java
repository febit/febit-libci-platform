/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.audit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import org.febit.libci.platform.boot.auth.ActorEnricher;
import org.febit.libci.platform.boot.auth.ActorResolver;
import org.febit.libci.platform.boot.bus.EventDispatcher;
import org.febit.libci.platform.common.audit.SysAuditDataBuilder;
import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.bus.EventBus;
import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.audit.SysAuditData;
import org.febit.libci.platform.common.domain.audit.SysAuditEvent;
import org.febit.libci.platform.common.domain.audit.SysAuditObjectType;
import org.febit.libci.platform.common.domain.audit.SysAuditType;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.DelegatedAppAuth;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.domain.operation.ActorImpl;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.common.web.ClientIpResolver;

import lombok.extern.jackson.Jacksonized;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.libci.platform.test.mock.GenericMocks.mockProvider;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuditsImplTest {

    private static final AppAuth ACCOUNT = AppAuthImpl.builder()
            .sid(7L)
            .kind(SubjectKind.USER)
            .identifier("user:7")
            .build();

    private final EventBus bus = mock(EventBus.class);

    private final ObjectProvider<AppAuth> authProvider = mockProvider(AppAuth.class);

    private final ClientIpResolver clientIp = ClientIpResolver.of(
            List.of("10.0.0.0/8"), ClientIpResolver.DEFAULT_HEADER);

    private final PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);

    private final ObjectProvider<ActorEnricher> enrichers = mockProvider(ActorEnricher.class);

    private final AuditsImpl audits;

    {
        when(enrichers.orderedStream()).thenReturn(Stream.of(
                (ActorEnricher) new ActorResolver(authProvider, clientIp)));
        audits = new AuditsImpl(new EventDispatcher(bus, txManager), enrichers);
    }

    private static SysAuditEvent.Builder auditBuilder() {
        return SysAuditEvent.builder()
                .eventType(SysAuditType.ACCOUNT_CREATED)
                .objectType(SysAuditObjectType.ACCOUNT)
                .objectId("7")
                .objectLabel("alice")
                .data(AccountCreatedData.builder()
                        .username("alice")
                        .kind(AccountKind.USER)
                        .build());
    }

    private static void withRequest(MockHttpServletRequest request) {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private SysAuditEvent published() {
        var captor = ArgumentCaptor.forClass(SysAuditEvent.class);
        verify(bus).publish(captor.capture());
        return captor.getValue();
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
        TransactionSynchronizationManager.clear();
    }

    @Test
    void publishesImmediatelyWithoutActiveTransaction() {
        audits.publish(auditBuilder());

        var event = published();
        assertNull(event.actor());
        assertEquals("7", event.objectId());
    }

    @Test
    void defersPublishUntilTransactionCommit() {
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            audits.publish(auditBuilder());

            verifyNoInteractions(bus);
            var syncs = TransactionSynchronizationManager.getSynchronizations();
            assertThat(syncs).hasSize(1);

            syncs.forEach(TransactionSynchronization::afterCommit);
            assertNull(published().actor());
        } finally {
            TransactionSynchronizationManager.clear();
        }
    }

    @Test
    void marksAnonymousActorWithoutId() {
        when(authProvider.getIfAvailable()).thenReturn(Auths.ANONYMOUS);

        audits.publish(auditBuilder());

        var actor = published().actor();
        assertEquals(ActorType.ANONYMOUS, actor.type());
        assertNull(actor.identifier());
    }

    @Test
    void marksSystemActorForSystemSubject() {
        when(authProvider.getIfAvailable()).thenReturn(Auths.SYSTEM);

        audits.publish(auditBuilder());

        var actor = published().actor();
        assertEquals(ActorType.SYSTEM, actor.type());
        assertNull(actor.identifier());
    }

    @Test
    void marksUserActorAndCapturesSourceIp() {
        when(authProvider.getIfAvailable()).thenReturn(ACCOUNT);
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("10.1.2.3");
        request.addHeader("X-Forwarded-For", "203.0.113.7");
        withRequest(request);

        audits.publish(auditBuilder());

        var event = published();
        assertEquals(ActorType.USER, event.actor().type());
        assertEquals(ACCOUNT.sid(), event.actor().accountId());
        assertEquals("203.0.113.7", event.actor().sourceIp());
    }

    @Test
    void fallsBackToRemoteAddressWhenForwardedForBlank() {
        when(authProvider.getIfAvailable()).thenReturn(ACCOUNT);
        var request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "   ");
        request.setRemoteAddr("198.51.100.9");
        withRequest(request);

        audits.publish(auditBuilder());

        assertEquals("198.51.100.9", published().actor().sourceIp());
    }

    @Test
    void leavesNoActorForAMachineToken() {
        when(authProvider.getIfAvailable()).thenReturn(AppAuthImpl.ofRunner(3L));
        var request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "203.0.113.7");
        withRequest(request);

        audits.publish(auditBuilder());

        // A machine token terminates at the platform actor, keeping its own identity.
        var actor = published().actor();
        assertEquals(ActorType.SYSTEM, actor.type());
        assertEquals("runner:3", actor.identifier());
    }

    @Test
    void fallsBackToSystemWhenDelegatedTargetIsMissing() {
        AppAuth delegated = DelegatedAppAuth.delegate(() -> null);
        when(authProvider.getIfAvailable()).thenReturn(delegated);

        audits.publish(auditBuilder());

        assertNull(published().actor());
    }

    @Test
    void keepsDeclaredActorType() {
        when(authProvider.getIfAvailable()).thenReturn(ACCOUNT);

        var declared = new ActorImpl(ActorType.EXTERNAL, "external:octocat", null);

        audits.publish(auditBuilder().actor(declared));

        assertSame(declared, published().actor());
    }

    @Test
    void fillsSourceIpForDeclaredUserActor() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("10.1.2.3");
        request.addHeader("X-Forwarded-For", "203.0.113.7");
        withRequest(request);

        audits.publish(auditBuilder().actor(new ActorImpl(ActorType.USER, "user:9", null)));

        var actor = published().actor();
        assertEquals("203.0.113.7", actor.sourceIp());
        assertEquals(9L, actor.accountId());
    }

    @Test
    void fillsSourceIpForDeclaredBotActor() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("10.1.2.3");
        request.addHeader("X-Forwarded-For", "203.0.113.7");
        withRequest(request);

        audits.publish(auditBuilder().actor(new ActorImpl(ActorType.BOT, "bot:8", null)));

        assertEquals("203.0.113.7", published().actor().sourceIp());
    }

    @Test
    void publishAfterCommitRunsInsideTransaction() {
        audits.publishAfterCommit(auditBuilder());

        verify(txManager).getTransaction(any());
        verify(txManager).commit(any());
        verify(bus).publish(any());
    }

    @Test
    void sourceIpIsNullOutsideRequestScope() {
        when(authProvider.getIfAvailable()).thenReturn(ACCOUNT);

        audits.publish(auditBuilder());

        var event = published();
        assertEquals(ActorType.USER, event.actor().type());
        assertNull(event.actor().sourceIp());
    }

    @Jacksonized
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record AccountCreatedData(
            @lombok.NonNull String username,
            @lombok.NonNull AccountKind kind
    ) implements SysAuditData {

        @Override
        public SysAuditType type() {
            return SysAuditType.ACCOUNT_CREATED;
        }

        public static class Builder implements SysAuditDataBuilder {
        }
    }

}
