/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.service;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.webhook.config.WebhookHeaders;
import org.febit.libci.platform.webhook.config.WebhookRetryProps;
import org.febit.libci.platform.webhook.config.WebhookRouting;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class WebhookRetryPolicyTest {

    private static final int MAX_RETRIES = 3;
    private static final Duration BACKOFF = Duration.ofSeconds(30);

    private final WebhookRetryPolicy policy = new WebhookRetryPolicy(new WebhookRetryProps(MAX_RETRIES, BACKOFF));

    private WebhookRetryPolicy.RetryPlan.Reschedule reschedule(Map<String, Object> headers, String routingKey) {
        return assertInstanceOf(
                WebhookRetryPolicy.RetryPlan.Reschedule.class,
                policy.planAndAdvance(headers, routingKey)
        );
    }

    @Test
    void absentRetryHeaderStartsFirstRetry() {
        var headers = new HashMap<String, Object>();

        var plan = reschedule(headers, "parking");

        assertEquals(1, plan.nextRetry());
        assertEquals(MAX_RETRIES, plan.maxRetries());
        assertThat(headers).containsEntry(WebhookHeaders.HEADER_RETRY, 1);
    }

    @Test
    void nonNumericRetryHeaderStartsFirstRetry() {
        var headers = new HashMap<String, Object>();
        headers.put(WebhookHeaders.HEADER_RETRY, "not-a-number");

        assertEquals(1, reschedule(headers, "parking").nextRetry());
    }

    @Test
    void numericRetryHeaderIncrements() {
        var headers = new HashMap<String, Object>();
        headers.put(WebhookHeaders.HEADER_RETRY, 2);

        assertEquals(3, reschedule(headers, "parking").nextRetry());
    }

    @Test
    void exhaustedAtMaxRetries() {
        var headers = new HashMap<String, Object>();
        headers.put(WebhookHeaders.HEADER_RETRY, MAX_RETRIES);

        var plan = assertInstanceOf(
                WebhookRetryPolicy.RetryPlan.Exhausted.class,
                policy.planAndAdvance(headers, "parking")
        );

        assertEquals(MAX_RETRIES, plan.retriesUsed());
        assertEquals(MAX_RETRIES, plan.maxRetries());
        assertThat(headers).containsEntry(WebhookHeaders.HEADER_RETRY, MAX_RETRIES);
    }

    @Test
    void exhaustedBeyondMaxRetries() {
        var headers = new HashMap<String, Object>();
        headers.put(WebhookHeaders.HEADER_RETRY, MAX_RETRIES + 1);

        assertInstanceOf(
                WebhookRetryPolicy.RetryPlan.Exhausted.class,
                policy.planAndAdvance(headers, "parking")
        );
    }

    @Test
    void routingKeyFromHeader() {
        var headers = new HashMap<String, Object>();
        headers.put(WebhookHeaders.HEADER_TRIGGER_RK, "webhook.push");

        assertEquals("webhook.push", reschedule(headers, "parking").routingKey());
    }

    @Test
    void routingKeyFallsBackToReceived() {
        assertEquals("webhook.tag", reschedule(new HashMap<>(), "webhook.tag").routingKey());
    }

    @Test
    void routingKeyFallsBackToAll() {
        var headers = new HashMap<String, Object>();
        headers.put(WebhookHeaders.HEADER_TRIGGER_RK, "   ");

        assertEquals(WebhookRouting.BINDING_KEY_ALL, reschedule(headers, null).routingKey());
    }

    @Test
    void deadlineUsesConfiguredBackoff() {
        var plan = reschedule(new HashMap<>(), "parking");

        assertThat(plan.deadline())
                .isBetween(
                        Instant.now().plus(BACKOFF).minusSeconds(5),
                        Instant.now().plus(BACKOFF).plusSeconds(5));
    }

    @Test
    void rescheduleCarriesOriginalHeaders() {
        var headers = new HashMap<String, Object>();
        headers.put("custom", "value");

        var plan = reschedule(headers, "parking");

        assertThat(plan.headers())
                .containsEntry("custom", "value")
                .containsEntry(WebhookHeaders.HEADER_RETRY, 1);
    }
}
