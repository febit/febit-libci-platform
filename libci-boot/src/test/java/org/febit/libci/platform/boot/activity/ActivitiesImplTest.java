/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.activity;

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
import org.febit.libci.platform.common.activity.ProjectActivityDataBuilder;
import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.bus.EventBus;
import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.domain.activity.ProjectActivityData;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;
import org.febit.libci.platform.common.domain.activity.ProjectActivityObjectType;
import org.febit.libci.platform.common.domain.activity.ProjectActivityType;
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

class ActivitiesImplTest {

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

    private final ActivitiesImpl activities;

    {
        when(enrichers.orderedStream()).thenReturn(Stream.of(
                (ActorEnricher) new ActorResolver(authProvider, clientIp)));
        activities = new ActivitiesImpl(new EventDispatcher(bus, txManager), enrichers);
    }

    private static ProjectActivityEvent.Builder activityBuilder() {
        return ProjectActivityEvent.builder()
                .projectId(7L)
                .eventType(ProjectActivityType.PROJECT_CREATED)
                .objectType(ProjectActivityObjectType.PROJECT)
                .objectId("7")
                .objectLabel("proj")
                .data(ProjectCreatedData.builder()
                        .name("proj")
                        .visibility(Visibility.PUBLIC)
                        .build());
    }

    private ProjectActivityEvent published() {
        var captor = ArgumentCaptor.forClass(ProjectActivityEvent.class);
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
        activities.publish(activityBuilder());

        var event = published();
        assertEquals(7L, event.projectId());
        assertNull(event.actor());
    }

    @Test
    void defersPublishUntilTransactionCommit() {
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            activities.publish(activityBuilder());

            verifyNoInteractions(bus);
            var syncs = TransactionSynchronizationManager.getSynchronizations();
            assertThat(syncs).hasSize(1);

            syncs.forEach(TransactionSynchronization::afterCommit);
            assertEquals(7L, published().projectId());
        } finally {
            TransactionSynchronizationManager.clear();
        }
    }

    @Test
    void marksUserActorAndCapturesSourceIp() {
        when(authProvider.getIfAvailable()).thenReturn(ACCOUNT);
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("10.1.2.3");
        request.addHeader("X-Forwarded-For", "203.0.113.7");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        activities.publish(activityBuilder());

        var event = published();
        assertEquals(ActorType.USER, event.actor().type());
        assertEquals(ACCOUNT.sid(), event.actor().accountId());
        assertEquals("203.0.113.7", event.actor().sourceIp());
    }

    @Test
    void marksAnonymousActorWithoutIdOrSourceIp() {
        when(authProvider.getIfAvailable()).thenReturn(Auths.ANONYMOUS);
        var request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "203.0.113.7");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        activities.publish(activityBuilder());

        var actor = published().actor();
        assertEquals(ActorType.ANONYMOUS, actor.type());
        assertNull(actor.identifier());
    }

    @Test
    void keepsDeclaredActorType() {
        when(authProvider.getIfAvailable()).thenReturn(ACCOUNT);

        var declared = new ActorImpl(ActorType.EXTERNAL, "external:octocat", null);

        activities.publish(activityBuilder().actor(declared));

        assertSame(declared, published().actor());
    }

    @Test
    void leavesNoActorForAMachineToken() {
        when(authProvider.getIfAvailable()).thenReturn(AppAuthImpl.ofRunner(3L));
        var request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "203.0.113.7");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        activities.publish(activityBuilder());

        // A machine token terminates at the platform actor, keeping its own identity.
        var actor = published().actor();
        assertEquals(ActorType.SYSTEM, actor.type());
        assertEquals("runner:3", actor.identifier());
    }

    @Test
    void fallsBackToSystemWhenDelegatedTargetIsMissing() {
        AppAuth delegated = DelegatedAppAuth.delegate(() -> null);
        when(authProvider.getIfAvailable()).thenReturn(delegated);

        activities.publish(activityBuilder());

        assertNull(published().actor());
    }

    @Test
    void publishAfterCommitRunsInsideTransaction() {
        activities.publishAfterCommit(activityBuilder());

        verify(txManager).getTransaction(any());
        verify(txManager).commit(any());
        verify(bus).publish(any());
    }

    @Jacksonized
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record ProjectCreatedData(
            @lombok.NonNull String name,
            @lombok.NonNull Visibility visibility
    ) implements ProjectActivityData {

        @Override
        public ProjectActivityType type() {
            return ProjectActivityType.PROJECT_CREATED;
        }

        public static class Builder implements ProjectActivityDataBuilder {
        }
    }
}
