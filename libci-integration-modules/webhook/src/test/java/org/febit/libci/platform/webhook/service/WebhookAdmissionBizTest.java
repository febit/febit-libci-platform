/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.service;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AuthAttrs;
import org.febit.libci.platform.common.domain.git.event.GitEventDecision;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;
import org.febit.libci.platform.webhook.WebhookErrors;
import org.febit.libci.platform.webhook.metrics.GitEventMetrics;
import org.febit.libci.platform.webhook.model.GitWebhookSubscription;
import org.febit.libci.platform.webhook.repository.GitWebhookRepo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebhookAdmissionBizTest {

    private static final long WEBHOOK_ID = 42L;

    @Mock
    private AppAuth auth;
    @Mock
    private GitWebhookRepo webhookRepo;
    @Mock
    private GitEventMetrics eventMetrics;

    @InjectMocks
    private WebhookAdmissionBiz biz;

    private static GitWebhookPO row(int tokenVersion) {
        var row = new GitWebhookPO();
        row.setId(WEBHOOK_ID);
        row.setRepoId(9101L);
        row.setProjectId(7L);
        row.setEnabled(true);
        row.setTokenVersion(tokenVersion);
        return row;
    }

    @Test
    void admitsMatchingVersion() {
        when(auth.sid()).thenReturn(WEBHOOK_ID);
        when(auth.attrs()).thenReturn(AuthAttrs.builder().webhookVersion(0).build());
        when(webhookRepo.findById(WEBHOOK_ID)).thenReturn(row(0));

        var result = biz.admit("push", "delivery-1");

        assertTrue(result.isSuccess());
        var subscription = result.getData();
        assertEquals(WEBHOOK_ID, subscription.webhookId());
        assertEquals(9101L, subscription.repoId());
        verifyNoInteractions(eventMetrics);
    }

    @Test
    void rejectsUnknownSubscription() {
        when(auth.sid()).thenReturn(WEBHOOK_ID);
        when(webhookRepo.findById(WEBHOOK_ID)).thenReturn(null);

        assertStaleRejected(biz.admit("push", "delivery-1"));
    }

    @Test
    void rejectsStaleVersion() {
        when(auth.sid()).thenReturn(WEBHOOK_ID);
        when(auth.attrs()).thenReturn(AuthAttrs.builder().webhookVersion(1).build());
        when(webhookRepo.findById(WEBHOOK_ID)).thenReturn(row(0));

        assertStaleRejected(biz.admit("push", "delivery-1"));
    }

    @Test
    void rejectsAbsentVersion() {
        when(auth.sid()).thenReturn(WEBHOOK_ID);
        when(auth.attrs()).thenReturn(AuthAttrs.builder().build());
        when(webhookRepo.findById(WEBHOOK_ID)).thenReturn(row(0));

        assertStaleRejected(biz.admit("push", "delivery-1"));
    }

    @Test
    void rejectsAbsentAttrs() {
        when(auth.sid()).thenReturn(WEBHOOK_ID);
        when(auth.attrs()).thenReturn(null);
        when(webhookRepo.findById(WEBHOOK_ID)).thenReturn(row(0));

        assertStaleRejected(biz.admit("push", "delivery-1"));
    }

    @Test
    void rejectOversizeRecordsInvalidMetric() {
        when(auth.sid()).thenReturn(WEBHOOK_ID);

        var result = biz.rejectOversize("push", "delivery-1");

        assertEquals(413, result.status());
        assertEquals(WebhookErrors.WEBHOOK_PAYLOAD_TOO_LARGE.name(), result.code());
        verify(eventMetrics).record(GitEventDecision.INVALID);
    }

    private void assertStaleRejected(IResponse<GitWebhookSubscription> result) {
        assertTrue(result.isFailed());
        assertEquals(401, result.status());
        assertEquals(WebhookErrors.WEBHOOK_TOKEN_STALE.name(), result.code());
        verify(eventMetrics).record(GitEventDecision.TOKEN_STALE);
    }
}
