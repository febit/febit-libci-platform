/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.domain.git.event.GitEvent;
import org.febit.libci.platform.common.domain.git.event.GitEventDecision;
import org.febit.libci.platform.common.util.Millis;
import org.febit.libci.platform.common.util.Uuid7;
import org.febit.libci.platform.jmodel.po.GitEventLogPO;
import org.febit.libci.platform.webhook.metrics.GitEventMetrics;
import org.febit.libci.platform.webhook.model.GitEventOutcome;
import org.febit.libci.platform.webhook.repository.dao.GitEventLogDao;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

@Slf4j
@Repository
@lombok.RequiredArgsConstructor
public class GitEventLogRepo {

    private static final int HTTP_OK = 200;

    private final GitEventLogDao dao;
    private final GitEventMetrics metrics;

    public List<GitEventLogPO> listByWebhookId(Long webhookId, int limit) {
        return dao.listByWebhookId(webhookId, limit);
    }

    private void save(
            GitEvent event,
            GitEventDecision decision,
            int httpStatus,
            @Nullable String error
    ) {
        var po = eventLogOf(event, decision);
        po.setResponseHttpStatus(httpStatus);
        po.setResponseError(error);
        dao.insert(po);
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveDisabled(GitEventOutcome.Disabled disabled) {
        var event = disabled.event();
        try {
            save(event, GitEventDecision.DISABLED, HTTP_OK, null);
            log.debug(
                    "[Webhook] delivery recorded webhookId={} delivery={} decision={} http={}",
                    event.context().webhookId(), event.context().deliveryId(), GitEventDecision.DISABLED, HTTP_OK
            );
        } catch (Exception e) {
            log.error(
                    "[Webhook] failed to record delivery webhookId={} delivery={} decision={}",
                    event.context().webhookId(), event.context().deliveryId(), GitEventDecision.DISABLED, e
            );
            metrics.recordLogWriteFailure(GitEventDecision.DISABLED);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveTrigger(GitEvent event, GitEventDecision decision, int httpStatus, @Nullable String error) {
        try {
            save(event, decision, httpStatus, error);
            log.debug(
                    "[Webhook] trigger recorded webhookId={} delivery={} decision={} http={}",
                    event.context().webhookId(), event.context().deliveryId(), decision, httpStatus
            );
        } catch (Exception e) {
            log.error(
                    "[Webhook] failed to record trigger webhookId={} delivery={} decision={}",
                    event.context().webhookId(), event.context().deliveryId(), decision, e
            );
            metrics.recordLogWriteFailure(decision);
        }
    }

    private static GitEventLogPO eventLogOf(GitEvent event, GitEventDecision decision) {
        var context = event.context();
        var po = new GitEventLogPO();

        var now = Millis.now();
        po.setId(Uuid7.next(now));
        po.setCreatedAt(now);

        po.setWebhookId(context.webhookId());
        po.setProjectId(context.projectId());
        po.setRepoId(event.gitRepoId());
        po.setDeliveryId(context.deliveryId());
        po.setTraceId(event.traceId());
        po.setOriginalKind(Objects.requireNonNull(context.originalKind(), "originalKind"));
        po.setKind(event.kind());
        po.setRef(event.ref());
        po.setDecision(decision);
        return po;
    }
}
