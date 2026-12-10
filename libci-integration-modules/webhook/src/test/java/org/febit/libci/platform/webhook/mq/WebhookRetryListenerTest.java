/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.mq;

import org.febit.common.rabbit.delay.DelayMessage;
import org.febit.common.rabbit.delay.DelayQueuePublishException;
import org.febit.common.rabbit.delay.RabbitDelayQueue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import org.febit.libci.platform.webhook.config.WebhookHeaders;
import org.febit.libci.platform.webhook.config.WebhookRetryProps;
import org.febit.libci.platform.webhook.config.WebhookRouting;
import org.febit.libci.platform.webhook.service.WebhookRetryPolicy;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class WebhookRetryListenerTest {

    private static final int MAX_RETRIES = 3;

    private static final Duration BACKOFF = Duration.ofSeconds(30);

    @Spy
    private final WebhookRetryProps props = new WebhookRetryProps(MAX_RETRIES, BACKOFF);

    @Mock
    private RabbitDelayQueue retryDelayQueue;

    private WebhookRetryListener listener;

    @BeforeEach
    void setUp() {
        listener = new WebhookRetryListener(new WebhookRetryPolicy(props), retryDelayQueue);
    }

    private static Message messageWith(Object retryHeader, String routingKeyHeader, String receivedRoutingKey) {
        var properties = new MessageProperties();
        properties.setMessageId("msg-1");
        if (retryHeader != null) {
            properties.setHeader(WebhookHeaders.HEADER_RETRY, retryHeader);
        }
        if (routingKeyHeader != null) {
            properties.setHeader(WebhookHeaders.HEADER_TRIGGER_RK, routingKeyHeader);
        }
        properties.setReceivedRoutingKey(receivedRoutingKey);
        return new Message("{\"eventId\":\"e1\"}".getBytes(StandardCharsets.UTF_8), properties);
    }

    private DelayMessage capturedDelayMessage() {
        var captor = ArgumentCaptor.forClass(DelayMessage.class);
        verify(retryDelayQueue).offer(captor.capture());
        return captor.getValue();
    }

    @Test
    void reschedulesWithIncrementedRetryAndHeaderRoutingKey() {
        var message = messageWith(0, "webhook.push", "parking");

        listener.on(message);

        var delayMessage = capturedDelayMessage();
        assertEquals("webhook.push", delayMessage.routingKey());
        assertEquals("{\"eventId\":\"e1\"}", new String(delayMessage.content(), StandardCharsets.UTF_8));
        assertThat(delayMessage.headers()).containsEntry(WebhookHeaders.HEADER_RETRY, 1);
        // The retry header must be visible on the original message, not only on the new one.
        assertThat(message.getMessageProperties().getHeaders()).containsEntry(WebhookHeaders.HEADER_RETRY, 1);
        assertThat(delayMessage.deadline())
                .isBetween(
                        Instant.now().plus(BACKOFF).minusSeconds(5),
                        Instant.now().plus(BACKOFF).plusSeconds(5));
    }

    @Test
    void fallsBackToReceivedRoutingKeyWhenHeaderMissing() {
        listener.on(messageWith(null, null, "webhook.tag"));

        assertEquals("webhook.tag", capturedDelayMessage().routingKey());
    }

    @Test
    void fallsBackToAllWhenHeaderIsBlankAndRoutingKeyMissing() {
        listener.on(messageWith(null, "   ", null));

        assertEquals(WebhookRouting.BINDING_KEY_ALL, capturedDelayMessage().routingKey());
    }

    @Test
    void ignoresNonNumericRetryHeader() {
        listener.on(messageWith("not-a-number", "webhook.push", "parking"));

        assertThat(capturedDelayMessage().headers()).containsEntry(WebhookHeaders.HEADER_RETRY, 1);
    }

    @Test
    void parksMessageWhenRetriesExhausted() {
        var message = messageWith(MAX_RETRIES, "webhook.push", "parking");

        assertThatThrownBy(() -> listener.on(message))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("msg-1");

        verify(retryDelayQueue, never()).offer(any());
    }

    @Test
    void propagatesSchedulingFailure() {
        doThrow(new DelayQueuePublishException("confirm timeout"))
                .when(retryDelayQueue).offer(any());

        assertThrows(DelayQueuePublishException.class, () -> listener.on(messageWith(0, "webhook.push", "parking")));
    }

    @Test
    void acceptsRetryHeaderAsNumber() {
        assertDoesNotThrow(() -> listener.on(messageWith(2, "webhook.push", "parking")));

        assertThat(capturedDelayMessage().headers()).containsEntry(WebhookHeaders.HEADER_RETRY, 3);
    }

    @Test
    void headersAreCarriedOverToDelayMessage() {
        var message = messageWith(0, "webhook.push", "parking");
        var headers = new HashMap<>(message.getMessageProperties().getHeaders());
        headers.put("custom", "value");
        message.getMessageProperties().setHeaders(headers);

        listener.on(message);

        assertThat(capturedDelayMessage().headers())
                .containsEntry(WebhookHeaders.HEADER_TRIGGER_RK, "webhook.push")
                .containsEntry("custom", "value");
    }
}
