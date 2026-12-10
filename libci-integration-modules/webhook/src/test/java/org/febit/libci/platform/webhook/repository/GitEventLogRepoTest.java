/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.event.EventActor;
import org.febit.libci.platform.common.domain.git.event.EventContext;
import org.febit.libci.platform.common.domain.git.event.GitEventDecision;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.domain.git.event.PushEvent;
import org.febit.libci.platform.common.domain.git.event.Ref;
import org.febit.libci.platform.common.domain.git.event.Repository;
import org.febit.libci.platform.jmodel.po.GitEventLogPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.webhook.metrics.GitEventMetrics;
import org.febit.libci.platform.webhook.model.GitEventOutcome;
import org.febit.libci.platform.webhook.repository.dao.GitEventLogDao;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@RealPostgresTest
class GitEventLogRepoTest {

    private static final long WEBHOOK_ID = 61L;
    private static final long PROJECT_ID = 7L;
    private static final Long REPO = 9101L;
    private static final UUID EVENT_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final String SHA = "0123456789abcdef0123456789abcdef01234567";

    private static EventContext context(String deliveryId) {
        return EventContext.builder()
                .traceId(EVENT_ID)
                .deliveryId(deliveryId)
                .originalKind("push")
                .version(EventContext.V1)
                .provider(GitInstanceKind.GITEA_CE)
                .repository(Repository.builder().id(REPO).fullPath("acme/demo").build())
                .webhookId(WEBHOOK_ID)
                .projectId(PROJECT_ID)
                .sender(EventActor.builder().id(1L).login("alice").build())
                .action(GitEventKind.PUSH)
                .protectedContext(false)
                .build();
    }

    private static PushEvent push() {
        return PushEvent.builder()
                .context(context("delivery-1"))
                .branch(new Ref("refs/heads/main", SHA))
                .totalCommits(1)
                .build();
    }

    private static GitEventLogRepo repo(GitEventLogDao dao) {
        return new GitEventLogRepo(dao, mock(GitEventMetrics.class));
    }

    @Test
    void saveTriggerCopiesTheEventFactsWithHttpAccepted(GitEventLogDao dao) {
        var repo = repo(dao);

        repo.saveTrigger(push(), GitEventDecision.OK, 202, null);

        var row = dao.listByWebhookId(WEBHOOK_ID, 10).getFirst();
        assertEquals(EVENT_ID, row.getTraceId());
        assertEquals("push", row.getOriginalKind());
        assertEquals(GitEventKind.PUSH, row.getKind());
        assertEquals("refs/heads/main", row.getRef());
        assertEquals(GitEventDecision.OK, row.getDecision());
        assertEquals(202, row.getResponseHttpStatus());
        assertNull(row.getResponseError());
    }

    @Test
    void saveDisabledWritesDecisionWithHttpOkAndNoError(GitEventLogDao dao) {
        var repo = repo(dao);

        repo.saveDisabled(GitEventOutcome.disabled(push()));

        var row = dao.listByWebhookId(WEBHOOK_ID, 10).getFirst();
        assertEquals(GitEventDecision.DISABLED, row.getDecision());
        assertEquals(200, row.getResponseHttpStatus());
        assertNull(row.getResponseError());
        assertEquals(EVENT_ID, row.getTraceId());
    }

    @Test
    void saveTriggerRecordsFailureStatusAndReason(GitEventLogDao dao) {
        var repo = repo(dao);

        repo.saveTrigger(push(), GitEventDecision.FAILED, 500, "mq down");

        var row = dao.listByWebhookId(WEBHOOK_ID, 10).getFirst();
        assertEquals(GitEventDecision.FAILED, row.getDecision());
        assertEquals(500, row.getResponseHttpStatus());
        assertEquals("mq down", row.getResponseError());
    }

    @Test
    void saveTriggerDoesNotPropagateDaoFailureButCountsIt() {
        var dao = mock(GitEventLogDao.class);
        var metrics = mock(GitEventMetrics.class);
        doThrow(new RuntimeException("db down")).when(dao).insert(any(GitEventLogPO.class));
        var repo = new GitEventLogRepo(dao, metrics);

        assertDoesNotThrow(() -> repo.saveTrigger(push(), GitEventDecision.FAILED, 500, "boom"));
        verify(metrics).recordLogWriteFailure(GitEventDecision.FAILED);
    }

    @Test
    void saveTriggerKeepsFilteredStatus(GitEventLogDao dao) {
        var repo = repo(dao);

        repo.saveTrigger(push(), GitEventDecision.FILTERED, 200, null);

        var row = dao.listByWebhookId(WEBHOOK_ID, 10).getFirst();
        assertEquals(GitEventDecision.FILTERED, row.getDecision());
        assertEquals(GitEventKind.PUSH, row.getKind());
    }
}
