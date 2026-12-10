/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.service;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.webhook.config.WebhookHeaders;
import org.febit.libci.platform.webhook.config.WebhookRetryProps;
import org.febit.libci.platform.webhook.config.WebhookRouting;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Map;

import static org.febit.lang.util.Defaults.nvl;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class WebhookRetryPolicy {

    private final WebhookRetryProps props;

    public RetryPlan planAndAdvance(Map<String, Object> headers, @Nullable String receivedRoutingKey) {
        var retry = readRetry(headers);
        var maxRetries = props.maxRetries();
        if (retry >= maxRetries) {
            return new RetryPlan.Exhausted(retry, maxRetries);
        }
        var next = retry + 1;
        headers.put(WebhookHeaders.HEADER_RETRY, next);
        var deadline = Instant.ofEpochMilli(System.currentTimeMillis() + props.backoff().toMillis());
        return new RetryPlan.Reschedule(
                next,
                maxRetries,
                readRoutingKey(headers, receivedRoutingKey),
                headers,
                deadline
        );
    }

    private static int readRetry(Map<String, Object> headers) {
        var v = headers.get(WebhookHeaders.HEADER_RETRY);
        if (v instanceof Number n) {
            return n.intValue();
        }
        if (v != null) {
            log.warn("[Webhook] Malformed retry header, starting from first retry value={}", v);
        }
        log.debug("[Webhook] Retry header absent, first delivery");
        return 0;
    }

    private static String readRoutingKey(Map<String, Object> headers, @Nullable String receivedRoutingKey) {
        var v = headers.get(WebhookHeaders.HEADER_TRIGGER_RK);
        if (v instanceof String s && !s.isBlank()) {
            return s;
        }
        // The trigger queue binds `#`, so falling back to it still routes the retry to the main queue.
        return nvl(receivedRoutingKey, WebhookRouting.BINDING_KEY_ALL);
    }

    public sealed interface RetryPlan
            permits RetryPlan.Exhausted, RetryPlan.Reschedule {

        record Exhausted(int retriesUsed, int maxRetries) implements RetryPlan {
        }

        record Reschedule(
                int nextRetry,
                int maxRetries,
                String routingKey,
                Map<String, Object> headers,
                Instant deadline
        ) implements RetryPlan {
        }
    }
}
