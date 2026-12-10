/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.bus.EventBus;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.event.EventActor;
import org.febit.libci.platform.common.domain.git.event.EventContext;
import org.febit.libci.platform.common.domain.git.event.GitEventDecision;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.domain.git.event.PushEvent;
import org.febit.libci.platform.common.domain.git.event.Ref;
import org.febit.libci.platform.common.domain.git.event.Repository;
import org.febit.libci.platform.webhook.WebhookErrors;
import org.febit.libci.platform.webhook.metrics.GitEventMetrics;
import org.febit.libci.platform.webhook.model.GitEventOutcome;
import org.febit.libci.platform.webhook.model.GitEventStage;
import org.febit.libci.platform.webhook.mq.PipelineTriggerEventPublisher;
import org.febit.libci.platform.webhook.repository.GitEventLogRepo;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitEventHandlerTest {

    private static final long WEBHOOK_ID = 42L;
    private static final long PROJECT_ID = 7L;
    private static final Long REPO_ID = 9101L;

    @Mock
    private GitEventLogRepo eventLogRepo;
    @Mock
    private GitEventMetrics eventMetrics;
    @Mock
    private EventBus bus;
    @Mock
    private PipelineTriggerPolicy triggerPolicy;
    @Mock
    private PipelineTriggerEventPublisher triggerEventPublisher;
    @InjectMocks
    private GitEventHandler handler;

    private static PushEvent pushEvent() {
        var context = EventContext.builder()
                .traceId(EventContext.traceId("delivery-1", GitEventKind.PUSH))
                .deliveryId("delivery-1")
                .version(EventContext.V1)
                .provider(GitInstanceKind.GITEA_CE)
                .repository(Repository.builder().id(REPO_ID).fullPath("group/repo").build())
                .webhookId(WEBHOOK_ID)
                .projectId(PROJECT_ID)
                .sender(EventActor.builder().login("alice").build())
                .action(GitEventKind.PUSH)
                .protectedContext(false)
                .build();
        return PushEvent.builder()
                .context(context)
                .branch(new Ref("refs/heads/main", "sha"))
                .build();
    }

    @Test
    void savesDisabledOutcomeBeforePublishing() {
        var disabled = GitEventOutcome.disabled(pushEvent());
        when(bus.publish(any())).thenReturn(CompletableFuture.completedFuture(null));

        handler.handle(disabled);

        InOrder order = inOrder(eventLogRepo, bus, eventMetrics);
        order.verify(eventLogRepo).saveDisabled(disabled);
        order.verify(bus).publish(disabled.event());
        order.verify(eventMetrics).record(GitEventDecision.DISABLED);
    }

    @Test
    void publishesAcceptedEventAndRecordsNoOutcome() {
        var event = pushEvent();
        when(bus.publish(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(triggerPolicy.decide(event)).thenReturn(GitEventDecision.FILTERED);

        handler.handle(GitEventOutcome.accepted(event));

        verify(bus).publish(event);
        verify(eventLogRepo).saveTrigger(event, GitEventDecision.FILTERED, 200, null);
        verify(eventLogRepo, never()).saveDisabled(any());
        verifyNoInteractions(eventMetrics);
    }

    @Test
    void emitsTriggerForAcceptedEventPassingPolicy() {
        var event = pushEvent();
        when(bus.publish(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(triggerPolicy.decide(event)).thenReturn(GitEventDecision.OK);

        handler.handle(GitEventOutcome.accepted(event));

        verify(triggerEventPublisher).emit(event);
        verify(eventLogRepo).saveTrigger(event, GitEventDecision.OK, 202, null);
    }

    @Test
    void recordsFailedTriggerWhenEmitThrows() {
        var event = pushEvent();
        when(bus.publish(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(triggerPolicy.decide(event)).thenReturn(GitEventDecision.OK);
        doThrow(new IllegalStateException("down")).when(triggerEventPublisher).emit(event);

        assertThrows(IllegalStateException.class, () -> handler.handle(GitEventOutcome.accepted(event)));

        verify(eventLogRepo).saveTrigger(event, GitEventDecision.FAILED, 500, "down");
    }

    @Test
    void countsArchiveFailureWithoutFailingWebhook() {
        var event = pushEvent();
        when(bus.publish(any())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("archive down")));
        when(triggerPolicy.decide(event)).thenReturn(GitEventDecision.FILTERED);

        handler.handle(GitEventOutcome.accepted(event));

        verify(eventMetrics).recordRefArchiveFailure();
        verify(eventLogRepo).saveTrigger(event, GitEventDecision.FILTERED, 200, null);
    }

    @Test
    void countsIgnoredOutcomeWithoutPublishing() {
        handler.handle(GitEventOutcome.ignored("unsupported or ping event: ping"));

        verify(eventMetrics).record(GitEventDecision.IGNORED);
        verifyNoInteractions(bus, eventLogRepo, triggerPolicy, triggerEventPublisher);
    }

    @Test
    void countsRejectedOutcomeWithoutPublishing() {
        handler.handle(GitEventOutcome.rejected(
                GitEventStage.BIND, WebhookErrors.WEBHOOK_BOUND_MISMATCH, "not bound"));

        verify(eventMetrics).record(GitEventDecision.BOUND_MISMATCH);
        verifyNoInteractions(bus, eventLogRepo, triggerPolicy, triggerEventPublisher);
    }
}
