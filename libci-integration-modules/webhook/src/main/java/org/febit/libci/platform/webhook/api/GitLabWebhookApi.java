/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.api;

import org.apache.commons.lang3.StringUtils;
import org.febit.boot.util.Errors;
import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.util.LimitedInputStream;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.common.webhook.WebhookPaths;
import org.febit.libci.platform.webhook.config.WebhookLimits;
import org.febit.libci.platform.webhook.model.GitEventOutcome;
import org.febit.libci.platform.webhook.model.gitlab.GitLabWebhookDelivery;
import org.febit.libci.platform.webhook.service.GitEventHandler;
import org.febit.libci.platform.webhook.service.GitLabWebhookEventBuilder;
import org.febit.libci.platform.webhook.service.WebhookAdmissionBiz;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import lombok.extern.slf4j.Slf4j;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;

@Slf4j
@Tag(name = "Webhooks")
@JsonApiMapping({
        WebhookPaths.GITLAB
})
@Validated
@lombok.RequiredArgsConstructor
public class GitLabWebhookApi implements IBasicApi {

    private final AppAuth auth;

    private final WebhookAdmissionBiz biz;
    private final GitLabWebhookEventBuilder builder;
    private final GitEventHandler handler;

    @Permissions.GitWebhook
    @Operation(description = "Handles GitLab webhook receiver.")
    @PostMapping
    @ApiResponse(responseCode = "401", description = "Webhook token is stale or the subscription no longer exists")
    @ApiResponse(responseCode = "403", description = "Webhook is bound to a different repository or scope")
    @ApiResponse(responseCode = "413", description = "Payload exceeds the size limit")
    @ApiResponse(responseCode = "422", description = "Payload could not be parsed or failed validation")
    public IResponse<Void> handle(
            @RequestHeader("X-Gitlab-Event")
            String eventType,
            @Size(max = 128)
            @RequestHeader(value = "Idempotency-Key", required = false)
            String idempotencyKey,
            @Size(max = 128)
            @RequestHeader(value = "X-Gitlab-Event-UUID", required = false)
            String eventUuid,
            HttpServletRequest request
    ) {
        var deliveryId = StringUtils.firstNonBlank(idempotencyKey, eventUuid);
        if (request.getContentLengthLong() > WebhookLimits.MAX_PAYLOAD_BYTES) {
            return biz.rejectOversize(eventType, deliveryId);
        }
        var admitted = biz.admit(eventType, deliveryId);
        if (admitted.isFailed()) {
            return admitted.cleanData();
        }
        var subscription = admitted.getData();

        LimitedInputStream limited;
        try {
            limited = new LimitedInputStream(request.getInputStream(), WebhookLimits.MAX_PAYLOAD_BYTES);
        } catch (IOException e) {
            log.error("[Webhook] failed to read payload webhookId={}", auth.sid(), e);
            return Errors.SYSTEM.response("Failed to read webhook payload");
        }

        var delivery = GitLabWebhookDelivery.builder()
                .id(deliveryId)
                .subscription(subscription)
                .eventType(eventType)
                .content(limited)
                .build();

        var outcome = builder.build(delivery);
        handler.handle(outcome);
        return switch (outcome) {
            case GitEventOutcome.Accepted _ ->
                    IResponse.ok(HttpStatus.ACCEPTED.value(), "accepted", "accepted", null);
            case GitEventOutcome.Disabled _ -> IResponse.ok("disabled", "disabled", null);
            case GitEventOutcome.Ignored ignored -> IResponse.ok("ignored", ignored.detail(), null);
            case GitEventOutcome.Rejected rejected -> rejected.error().response("{0}", rejected.detail());
        };
    }
}
