/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.service;

import org.febit.lang.protocol.IResponse;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.webhook.WebhookErrors;
import org.febit.libci.platform.webhook.metrics.GitEventMetrics;
import org.febit.libci.platform.webhook.model.GitEventStage;
import org.febit.libci.platform.webhook.model.GitWebhookSubscription;
import org.febit.libci.platform.webhook.repository.GitWebhookRepo;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class WebhookAdmissionBiz {

    private final AppAuth auth;
    private final GitWebhookRepo webhookRepo;
    private final GitEventMetrics eventMetrics;

    public IResponse<GitWebhookSubscription> admit(String eventType, @Nullable String deliveryId) {
        var row = webhookRepo.findById(auth.sid());
        if (row == null) {
            return reject(
                    eventType, deliveryId, GitEventStage.ADMIT,
                    WebhookErrors.WEBHOOK_TOKEN_STALE, "webhook not found: " + auth.sid()
            );
        }
        var attrs = auth.attrs();
        var version = attrs == null ? null : attrs.webhookVersion();
        if (version == null || !version.equals(row.getTokenVersion())) {
            // Absent version fails closed: only a webhook token carries `wv`, so a subject without it is not this webhook.
            return reject(
                    eventType, deliveryId, GitEventStage.ADMIT,
                    WebhookErrors.WEBHOOK_TOKEN_STALE, "token version mismatch"
            );
        }
        return IResponse.ok(GitWebhookSubscription.of(row));
    }

    public IResponse<Void> rejectOversize(String eventType, @Nullable String deliveryId) {
        return reject(
                eventType, deliveryId, GitEventStage.PARSE,
                WebhookErrors.WEBHOOK_PAYLOAD_TOO_LARGE, "payload too large"
        );
    }

    private <T> IResponse<T> reject(
            String eventType,
            @Nullable String deliveryId,
            GitEventStage stage,
            WebhookErrors error,
            String detail
    ) {
        eventMetrics.record(error.getDecision());
        log.warn(
                "[Webhook] delivery rejected stage={} webhookId={} type={} delivery={} code={} message={}",
                stage, auth.sid(), eventType, deliveryId, error.name(), detail
        );
        return error.response("{0}", detail).cleanData();
    }
}
