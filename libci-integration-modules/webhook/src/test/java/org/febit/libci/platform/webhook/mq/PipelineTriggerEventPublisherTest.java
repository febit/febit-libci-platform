/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.mq;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.event.EventActor;
import org.febit.libci.platform.common.domain.git.event.EventContext;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.domain.git.event.PushEvent;
import org.febit.libci.platform.common.domain.git.event.Ref;
import org.febit.libci.platform.common.domain.git.event.Repository;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.operation.Actors;
import org.febit.libci.platform.common.domain.pipeline.PipelineSource;
import org.febit.libci.platform.common.web.ActorKeys;
import org.febit.libci.platform.webhook.config.WebhookHeaders;
import org.febit.libci.platform.webhook.config.WebhookRouting;
import org.febit.libci.platform.workflow.contract.model.PipelineTriggerParams;

import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PipelineTriggerEventPublisherTest {

    private static final long WEBHOOK_ID = 61L;
    private static final Long REPO_ID = 9101L;
    private static final String SHA = "0123456789abcdef0123456789abcdef01234567";

    @Mock
    private RabbitTemplate rabbit;

    @InjectMocks
    private PipelineTriggerEventPublisher publisher;

    private static PushEvent push(@Nullable String commitSha) {
        return push(commitSha, EventActor.builder().login("alice").build());
    }

    private static PushEvent push(@Nullable String commitSha, EventActor sender) {
        var context = EventContext.builder()
                .traceId(UUID.fromString("11111111-2222-3333-4444-555555555555"))
                .deliveryId("delivery-1")
                .originalKind("push")
                .version(EventContext.V1)
                .provider(GitInstanceKind.GITEA_CE)
                .repository(Repository.builder().id(REPO_ID).fullPath("acme/demo").build())
                .webhookId(WEBHOOK_ID)
                .sender(sender)
                .action(GitEventKind.PUSH)
                .protectedContext(false)
                .build();
        return PushEvent.builder()
                .context(context)
                .branch(new Ref("refs/heads/main", commitSha))
                .totalCommits(1)
                .build();
    }

    @Test
    void emit_publishesParamsAndActor() {
        publisher.emit(push(SHA));

        var captor = ArgumentCaptor.forClass(Message.class);
        verify(rabbit).convertAndSend(
                eq(WebhookRouting.TRIGGER_EXCHANGE),
                eq("gitea_ce.push"),
                captor.capture()
        );
        var props = captor.getValue().getMessageProperties();
        assertEquals("11111111-2222-3333-4444-555555555555", props.getMessageId());
        assertEquals(GitInstanceKind.GITEA_CE.name(), props.getHeader(WebhookHeaders.HEADER_PROVIDER));
        assertEquals(GitEventKind.PUSH.getValue(), props.getHeader(WebhookHeaders.HEADER_ACTION));
        assertEquals("gitea_ce.push", props.getHeader(WebhookHeaders.HEADER_TRIGGER_RK));
        assertEquals(MessageProperties.CONTENT_TYPE_JSON, props.getContentType());
        assertEquals(MessageDeliveryMode.PERSISTENT, props.getDeliveryMode());

        var form = JacksonUtils.parse(
                new String(captor.getValue().getBody(), StandardCharsets.UTF_8), PipelineTriggerParams.class
        );
        assertEquals(REPO_ID, form.gitRepoId());
        assertEquals("refs/heads/main", form.ref());
        assertEquals(SHA, form.commitSha());
        assertEquals(PipelineSource.PUSH, form.source());
        assertEquals(Boolean.FALSE, form.protectedContext());
        assertEquals("11111111-2222-3333-4444-555555555555", form.traceId());
        assertEquals(Boolean.TRUE, form.traceIdExclusive());
        assertNotNull(form.event());

        var actor = Actors.decode(props.getHeader(ActorKeys.HEADER_NAME));
        assertEquals("external:alice", assertInstanceOf(Actor.class, actor).identifier());
    }

    @Test
    void emit_omitsActorHeaderWhenSenderHasNoUsableName() {
        publisher.emit(push(SHA, EventActor.builder().build()));

        var captor = ArgumentCaptor.forClass(Message.class);
        verify(rabbit).convertAndSend(anyString(), anyString(), captor.capture());
        assertNull(captor.getValue().getMessageProperties().getHeader(ActorKeys.HEADER_NAME));
    }

    @Test
    void emit_propagatesPublishFailure() {
        doThrow(new AmqpException("broker down"))
                .when(rabbit).convertAndSend(anyString(), anyString(), any(Object.class));

        assertThrows(AmqpException.class, () -> publisher.emit(push(SHA)));
    }
}
