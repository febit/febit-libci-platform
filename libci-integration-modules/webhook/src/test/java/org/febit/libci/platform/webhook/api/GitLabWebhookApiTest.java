/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.api;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.event.EventActor;
import org.febit.libci.platform.common.domain.git.event.EventContext;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.domain.git.event.PushEvent;
import org.febit.libci.platform.common.domain.git.event.Ref;
import org.febit.libci.platform.common.domain.git.event.Repository;
import org.febit.libci.platform.common.util.LimitedInputStream;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;
import org.febit.libci.platform.webhook.WebhookErrors;
import org.febit.libci.platform.webhook.config.WebhookLimits;
import org.febit.libci.platform.webhook.model.GitEventOutcome;
import org.febit.libci.platform.webhook.model.GitEventStage;
import org.febit.libci.platform.webhook.model.GitWebhookSubscription;
import org.febit.libci.platform.webhook.model.gitlab.GitLabWebhookDelivery;
import org.febit.libci.platform.webhook.service.GitEventHandler;
import org.febit.libci.platform.webhook.service.GitLabWebhookEventBuilder;
import org.febit.libci.platform.webhook.service.WebhookAdmissionBiz;

import org.jspecify.annotations.Nullable;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitLabWebhookApiTest {

    private static final long WEBHOOK_ID = 42L;
    private static final long PROJECT_ID = 7L;
    private static final Long REPO_ID = 9101L;
    private static final String DELIVERY_ID = "delivery-1";

    @Mock
    private AppAuth auth;
    @Mock
    private WebhookAdmissionBiz biz;
    @Mock
    private GitLabWebhookEventBuilder builder;
    @Mock
    private GitEventHandler handler;
    @InjectMocks
    private GitLabWebhookApi api;

    private static GitWebhookSubscription subscription() {
        var row = new GitWebhookPO();
        row.setId(WEBHOOK_ID);
        row.setRepoId(REPO_ID);
        row.setProjectId(PROJECT_ID);
        row.setEnabled(true);
        row.setTokenVersion(0);
        return GitWebhookSubscription.of(row);
    }

    @BeforeEach
    void givenAdmittedSubscription() {
        lenient().when(biz.admit(anyString(), any())).thenReturn(IResponse.ok(subscription()));
    }

    private static MockHttpServletRequest request(String body) {
        var request = new MockHttpServletRequest();
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        return request;
    }

    private static EventContext context() {
        return EventContext.builder()
                .traceId(EventContext.traceId(DELIVERY_ID, GitEventKind.PUSH))
                .deliveryId(DELIVERY_ID)
                .version(EventContext.V1)
                .provider(GitInstanceKind.GITLAB_CE)
                .webhookId(WEBHOOK_ID)
                .projectId(PROJECT_ID)
                .repository(Repository.builder().id(REPO_ID).fullPath("group/repo").build())
                .sender(EventActor.builder().id(1L).login("alice").build())
                .action(GitEventKind.PUSH)
                .protectedContext(false)
                .build();
    }

    private static PushEvent pushEvent() {
        return PushEvent.builder()
                .context(context())
                .branch(new Ref("refs/heads/main", "sha"))
                .build();
    }

    private GitLabWebhookDelivery captured() {
        var captor = ArgumentCaptor.forClass(GitLabWebhookDelivery.class);
        verify(builder).build(captor.capture());
        return captor.getValue();
    }

    @TableTest("""
        Scenario                  | idempotencyKey | eventUuid  | expectDeliveryId
        absent                    |                |            |
        event uuid only           |                | delivery-1 | delivery-1
        idempotency key only      | delivery-2    |            | delivery-2
        idempotency key preferred | delivery-1    | delivery-2 | delivery-1
        """)
    void normalizesDeliveryId(String idempotencyKey, String eventUuid, @Nullable String expectDeliveryId) {
        when(builder.build(any())).thenReturn(GitEventOutcome.ignored("ignored"));

        api.handle("Push Hook", idempotencyKey, eventUuid, request("{}"));

        var delivery = captured();
        assertEquals(expectDeliveryId, delivery.id());
        assertEquals(WEBHOOK_ID, delivery.subscription().webhookId());
        assertEquals("Push Hook", delivery.eventType());
        assertInstanceOf(LimitedInputStream.class, delivery.content());
    }

    @Test
    void mapsAcceptedToHttp202() {
        when(builder.build(any())).thenReturn(GitEventOutcome.accepted(pushEvent()));

        var result = api.handle("Push Hook", DELIVERY_ID, null, request("{}"));

        assertEquals(202, result.status());
        assertEquals("accepted", result.code());
        assertNull(result.getData());
    }

    @Test
    void mapsDisabledToHttp200() {
        when(builder.build(any())).thenReturn(GitEventOutcome.disabled(pushEvent()));

        var result = api.handle("Push Hook", DELIVERY_ID, null, request("{}"));

        assertEquals(200, result.status());
        assertEquals("disabled", result.code());
    }

    @Test
    void mapsIgnoredToHttp200WithDetail() {
        when(builder.build(any())).thenReturn(GitEventOutcome.ignored("unsupported event: Deployment Hook"));

        var result = api.handle("Deployment Hook", DELIVERY_ID, null, request("{}"));

        assertEquals(200, result.status());
        assertEquals("ignored", result.code());
        assertEquals("unsupported event: Deployment Hook", result.message());
    }

    @Test
    void mapsRejectedToFailedErrorResponse() {
        when(builder.build(any())).thenReturn(GitEventOutcome.rejected(
                GitEventStage.BIND, WebhookErrors.WEBHOOK_BOUND_MISMATCH, "not bound to {0}", "group/repo"));

        var result = api.handle("Push Hook", DELIVERY_ID, null, request("{}"));

        assertTrue(result.isFailed());
        assertEquals(403, result.status());
        assertEquals(WebhookErrors.WEBHOOK_BOUND_MISMATCH.name(), result.code());
        assertEquals("not bound to group/repo", result.message());
    }

    @Test
    void propagatesAdmissionRejectionWithoutReadingBody() {
        when(biz.admit("Push Hook", DELIVERY_ID)).thenReturn(
                WebhookErrors.WEBHOOK_TOKEN_STALE.response("{0}", "webhook not found: 42"));

        var result = api.handle("Push Hook", DELIVERY_ID, null, request("{"));

        assertTrue(result.isFailed());
        assertEquals(401, result.status());
        assertEquals(WebhookErrors.WEBHOOK_TOKEN_STALE.name(), result.code());
        verifyNoInteractions(builder, handler);
    }

    @Test
    void rejectsDeclaredOversizeWithoutReadingBody() {
        var oversized = mock(HttpServletRequest.class);
        when(oversized.getContentLengthLong()).thenReturn((long) WebhookLimits.MAX_PAYLOAD_BYTES + 1);
        when(biz.rejectOversize("Push Hook", DELIVERY_ID)).thenReturn(
                WebhookErrors.WEBHOOK_PAYLOAD_TOO_LARGE.response("{0}", "payload too large"));

        var result = api.handle("Push Hook", DELIVERY_ID, null, oversized);

        assertEquals(413, result.status());
        assertEquals(WebhookErrors.WEBHOOK_PAYLOAD_TOO_LARGE.name(), result.code());
        verifyNoInteractions(builder, handler);
    }

    @Test
    void reportsUnreadableBody() throws IOException {
        var unreadable = mock(HttpServletRequest.class);
        when(unreadable.getInputStream()).thenThrow(new IOException("boom"));

        var result = api.handle("Push Hook", DELIVERY_ID, null, unreadable);

        assertTrue(result.isFailed());
        verifyNoInteractions(builder, handler);
    }
}
