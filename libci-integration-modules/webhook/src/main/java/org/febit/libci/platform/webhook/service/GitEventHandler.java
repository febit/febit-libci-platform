/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.service;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.bus.EventBus;
import org.febit.libci.platform.common.domain.git.event.GitEvent;
import org.febit.libci.platform.common.domain.git.event.GitEventDecision;
import org.febit.libci.platform.webhook.metrics.GitEventMetrics;
import org.febit.libci.platform.webhook.model.GitEventOutcome;
import org.febit.libci.platform.webhook.mq.PipelineTriggerEventPublisher;
import org.febit.libci.platform.webhook.repository.GitEventLogRepo;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import static org.febit.lang.util.Defaults.nvl;

@Slf4j
@Service
@RequiredArgsConstructor
public class GitEventHandler {

    private static final int HTTP_OK = 200;
    private static final int HTTP_ACCEPTED = 202;
    private static final int HTTP_SERVER_ERROR = 500;

    private final GitEventLogRepo eventLogRepo;
    private final GitEventMetrics eventMetrics;
    private final EventBus bus;

    private final PipelineTriggerPolicy triggerPolicy;
    private final PipelineTriggerEventPublisher triggerEventPublisher;

    public void handle(GitEventOutcome outcome) {
        switch (outcome) {
            case GitEventOutcome.Ignored _ -> eventMetrics.record(GitEventDecision.IGNORED);
            case GitEventOutcome.Accepted(var event) -> {
                publishArchive(event);
                publishTrigger(event);
            }
            case GitEventOutcome.Disabled disabled -> {
                eventLogRepo.saveDisabled(disabled);
                publishArchive(disabled.event());
                eventMetrics.record(GitEventDecision.DISABLED);
            }
            case GitEventOutcome.Rejected(var stage, var error, var detail) -> {
                eventMetrics.record(error.getDecision());
                log.warn(
                        "[Webhook] delivery rejected stage={} code={} message={}",
                        stage, error.name(), detail
                );
            }
        }
    }

    private void publishArchive(GitEvent event) {
        bus.publish(event).whenComplete((unused, error) -> {
            if (error != null) {
                eventMetrics.recordRefArchiveFailure();
            }
        });
    }

    private void publishTrigger(GitEvent event) {
        var decision = triggerPolicy.decide(event);
        if (decision != GitEventDecision.OK) {
            eventLogRepo.saveTrigger(event, decision, HTTP_OK, null);
            return;
        }
        try {
            triggerEventPublisher.emit(event);
        } catch (RuntimeException e) {
            var reason = nvl(e.getMessage(), e.getClass().getSimpleName());
            eventLogRepo.saveTrigger(event, GitEventDecision.FAILED, HTTP_SERVER_ERROR, reason);
            throw e;
        }
        eventLogRepo.saveTrigger(event, GitEventDecision.OK, HTTP_ACCEPTED, null);
    }
}
