/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.mq;

import org.apache.commons.lang3.StringUtils;
import org.febit.lang.jackson.JacksonUtils;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.auth.SubjectIds;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.domain.git.event.GitEvent;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.operation.ActorImpl;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.common.domain.operation.Actors;
import org.febit.libci.platform.common.web.ActorKeys;
import org.febit.libci.platform.common.web.RequestIdKeys;
import org.febit.libci.platform.webhook.config.WebhookBeanNames;
import org.febit.libci.platform.webhook.config.WebhookHeaders;
import org.febit.libci.platform.webhook.config.WebhookRouting;
import org.febit.libci.platform.workflow.contract.model.PipelineTriggerParams;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;

@Component
@RequiredArgsConstructor
public class PipelineTriggerEventPublisher {

    @Qualifier(WebhookBeanNames.TRIGGER_RABBIT_TEMPLATE_BEAN_NAME)
    private final RabbitTemplate rabbit;

    private static @Nullable Actor actorOf(GitEvent event) {
        var sender = event.sender();
        var login = StringUtils.firstNonBlank(sender.login(), sender.name(), sender.email());
        if (login == null) {
            return null;
        }
        return new ActorImpl(ActorType.EXTERNAL, SubjectIds.of(SubjectKind.EXTERNAL, login), null);
    }

    private static PipelineTriggerParams paramsOf(GitEvent e) {
        return PipelineTriggerParams.builder()
                .gitRepoId(e.gitRepoId())
                .ref(e.ref())
                .commitSha(e.commitSha())
                .source(e.kind().source())
                .protectedContext(e.context().protectedContext())
                .traceId(e.traceId().toString())
                .traceIdExclusive(true)
                .deliveryId(e.context().deliveryId())
                .kind(e.kind())
                .event(e)
                .build();
    }

    private static Message messageOf(GitEvent event, PipelineTriggerParams form, String routingKey) {
        var props = new MessageProperties();
        props.setMessageId(event.traceId().toString());
        props.setHeader(WebhookHeaders.HEADER_PROVIDER, event.provider().name());
        props.setHeader(WebhookHeaders.HEADER_ACTION, event.kind().getValue());
        props.setHeader(WebhookHeaders.HEADER_TRIGGER_RK, routingKey);

        var actor = actorOf(event);
        if (actor != null) {
            props.setHeader(ActorKeys.HEADER_NAME, Actors.encode(actor));
        }

        var requestId = MDC.get(RequestIdKeys.MDC_KEY);
        if (requestId != null) {
            props.setHeader(RequestIdKeys.HEADER_NAME, requestId);
        }

        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setDeliveryMode(MessageDeliveryMode.PERSISTENT);

        var body = JacksonUtils.jsonify(form).getBytes(StandardCharsets.UTF_8);
        return new Message(body, props);
    }

    public void emit(GitEvent event) {
        var key = WebhookRouting.routingKey(event.provider(), event.kind());
        var message = messageOf(event, paramsOf(event), key);
        rabbit.convertAndSend(WebhookRouting.TRIGGER_EXCHANGE, key, message);
    }

}
