/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.service;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.git.event.GitEvent;
import org.febit.libci.platform.common.domain.git.event.GitEventDecision;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.git.RefMatcher;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;
import org.febit.libci.platform.webhook.repository.GitWebhookRepo;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class PipelineTriggerPolicy {

    private final GitWebhookRepo repo;

    public GitEventDecision decide(GitEvent event) {
        var eventId = event.traceId();
        if (event.kind() == GitEventKind.COMMAND) {
            log.debug("[Webhook] command trigger is not enabled, skip eventId={}", eventId);
            return GitEventDecision.IGNORED;
        }
        if (!event.triggerable()) {
            log.debug("[Webhook] not triggerable, skip eventId={} action={}", eventId, event.kind());
            return GitEventDecision.IGNORED;
        }

        var webhook = repo.findById(event.context().webhookId());
        if (webhook == null) {
            log.warn("[Webhook] Webhook not found webhookId={} eventId={}, skip",
                    event.context().webhookId(), eventId);
            return GitEventDecision.FILTERED;
        }

        if (!matches(webhook, event)) {
            log.info("[Webhook] Filtered by webhook config webhookId={} repo={} action={} ref={}",
                    webhook.getId(), event.gitRepoId(), event.kind(), event.ref());
            return GitEventDecision.FILTERED;
        }
        return GitEventDecision.OK;
    }

    private static boolean matches(GitWebhookPO webhook, GitEvent event) {
        var events = webhook.getEvents();
        if (events == null || events.isEmpty()) {
            return false;
        }
        return events.contains(event.kind()) && refMatches(webhook, event);
    }

    private static boolean refMatches(GitWebhookPO webhook, GitEvent event) {
        try {
            return RefMatcher.matchesRef(webhook.getRefsInclude(), webhook.getRefsExclude(), event.ref());
        } catch (RuntimeException e) {
            // An uncompilable REGEX (legacy row) must drop this event, not fail the whole delivery path.
            log.warn("[Webhook] Ref matching failed webhookId={} ref={}", webhook.getId(), event.ref(), e);
            return false;
        }
    }
}
