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
import org.febit.libci.platform.webhook.model.gitea.GiteaWebhookDelivery;
import org.febit.libci.platform.webhook.service.GitEventHandler;
import org.febit.libci.platform.webhook.service.GiteaWebhookEventBuilder;
import org.febit.libci.platform.webhook.service.WebhookAdmissionBiz;

import org.jspecify.annotations.Nullable;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GiteaWebhookEventBuilderApiTest {

    private static final long WEBHOOK_ID = 42L;
    private static final long PROJECT_ID = 7L;
    private static final Long REPO_ID = 9101L;
    private static final String DELIVERY_ID = "delivery-1";

    @Mock
    private AppAuth auth;
    @Mock
    private WebhookAdmissionBiz biz;
    @Mock
    private GiteaWebhookEventBuilder builder;
    @Mock
    private GitEventHandler handler;
    @InjectMocks
    private GiteaWebhookApi api;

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
                .provider(GitInstanceKind.GITEA_CE)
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

    private GiteaWebhookDelivery captured() {
        var captor = ArgumentCaptor.forClass(GiteaWebhookDelivery.class);
        verify(builder).build(captor.capture());
        return captor.getValue();
    }

    @TableTest("""
        Scenario       | deliveryId | expectDeliveryId
        absent         |            |
        blank          | "  "       |
        passed through | delivery-1 | delivery-1
        """)
    void normalizesDeliveryId(String deliveryId, @Nullable String expectDeliveryId) {
        when(builder.build(any())).thenReturn(GitEventOutcome.ignored("ignored"));

        api.handle("push", deliveryId, request("{}"));

        var delivery = captured();
        assertEquals(expectDeliveryId, delivery.id());
        assertEquals(WEBHOOK_ID, delivery.subscription().webhookId());
        assertEquals(REPO_ID, delivery.subscription().repoId());
        assertEquals(PROJECT_ID, delivery.subscription().projectId());
        assertTrue(delivery.subscription().enabled());
        assertEquals("push", delivery.eventType());
        assertInstanceOf(LimitedInputStream.class, delivery.content());
    }

    @Test
    void returnsResponseWithoutEventData() {
        when(builder.build(any())).thenReturn(GitEventOutcome.accepted(pushEvent()));

        var result = api.handle("push", DELIVERY_ID, request("{}"));

        assertTrue(result.isSuccess());
        assertNull(result.getData());
    }

    @Test
    void mapsAcceptedToHttp202() {
        when(builder.build(any())).thenReturn(GitEventOutcome.accepted(pushEvent()));

        var result = api.handle("push", DELIVERY_ID, request("{}"));

        assertEquals(202, result.status());
        assertEquals("accepted", result.code());
    }

    @Test
    void mapsDisabledToHttp200() {
        when(builder.build(any())).thenReturn(GitEventOutcome.disabled(pushEvent()));

        var result = api.handle("push", DELIVERY_ID, request("{}"));

        assertEquals(200, result.status());
        assertEquals("disabled", result.code());
    }

    @Test
    void mapsIgnoredToHttp200WithDetail() {
        when(builder.build(any())).thenReturn(
                GitEventOutcome.ignored("unsupported or ping event: ping"));

        var result = api.handle("push", DELIVERY_ID, request("{}"));

        assertEquals(200, result.status());
        assertEquals("ignored", result.code());
        assertEquals("unsupported or ping event: ping", result.message());
    }

    @Test
    void mapsRejectedToFailedErrorResponse() {
        when(builder.build(any())).thenReturn(GitEventOutcome.rejected(
                GitEventStage.BIND, WebhookErrors.WEBHOOK_BOUND_MISMATCH, "not bound to {0}", "group/repo"));

        var result = api.handle("push", DELIVERY_ID, request("{}"));

        assertTrue(result.isFailed());
        assertEquals(403, result.status());
        assertEquals(WebhookErrors.WEBHOOK_BOUND_MISMATCH.name(), result.code());
        assertEquals("not bound to group/repo", result.message());
    }

    @Test
    void propagatesAdmissionRejectionWithoutReadingBody() {
        when(biz.admit("push", DELIVERY_ID)).thenReturn(
                WebhookErrors.WEBHOOK_TOKEN_STALE.response("{0}", "webhook not found: 42"));

        var result = api.handle("push", DELIVERY_ID, request("{"));

        assertTrue(result.isFailed());
        assertEquals(401, result.status());
        assertEquals(WebhookErrors.WEBHOOK_TOKEN_STALE.name(), result.code());
        verifyNoInteractions(builder, handler);
    }

    @Test
    void rejectsDeclaredOversizeWithoutReadingBody() {
        var oversized = mock(HttpServletRequest.class);
        when(oversized.getContentLengthLong()).thenReturn((long) WebhookLimits.MAX_PAYLOAD_BYTES + 1);
        when(biz.rejectOversize("push", DELIVERY_ID)).thenReturn(
                WebhookErrors.WEBHOOK_PAYLOAD_TOO_LARGE.response("{0}", "payload too large"));

        var result = api.handle("push", DELIVERY_ID, oversized);

        assertEquals(413, result.status());
        assertEquals(WebhookErrors.WEBHOOK_PAYLOAD_TOO_LARGE.name(), result.code());
        verifyNoInteractions(builder, handler);
    }

    @Test
    void acceptsPayloadDeclaredExactlyAtTheLimit() throws IOException {
        var bounded = mock(HttpServletRequest.class);
        when(bounded.getContentLengthLong()).thenReturn((long) WebhookLimits.MAX_PAYLOAD_BYTES);
        when(bounded.getInputStream()).thenReturn(request("{}").getInputStream());
        when(builder.build(any())).thenReturn(GitEventOutcome.ignored("ignored"));

        var result = api.handle("push", DELIVERY_ID, bounded);

        assertTrue(result.isSuccess());
        var delivery = captured();
        assertInstanceOf(LimitedInputStream.class, delivery.content());
    }

    /**
     * An unreadable body is a transport failure, not a delivery outcome: it must not reach the pipeline.
     */
    @Test
    void reportsUnreadableBody() throws IOException {
        var unreadable = mock(HttpServletRequest.class);
        when(unreadable.getInputStream()).thenThrow(new IOException("boom"));

        var result = api.handle("push", DELIVERY_ID, unreadable);

        assertTrue(result.isFailed());
        verifyNoInteractions(builder, handler);
    }
}
