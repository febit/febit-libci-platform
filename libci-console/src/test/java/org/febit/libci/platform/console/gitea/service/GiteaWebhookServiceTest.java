/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.service;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.clients.gitea.GiteaWebhookApi;
import org.febit.libci.platform.clients.gitea.model.GiteaHook;
import org.febit.libci.platform.clients.gitea.model.GiteaHookCreateForm;
import org.febit.libci.platform.clients.gitea.model.GiteaHookEditForm;
import org.febit.libci.platform.clients.gitea.model.GiteaRepoSubject;
import org.febit.libci.platform.common.domain.auth.GitWebhookToken;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.config.SiteProps;
import org.febit.libci.platform.console.gitea.model.GiteaWebhookTargetForm;
import org.febit.libci.platform.console.gitea.model.GiteaWebhookVO;
import org.febit.libci.platform.console.model.git.GitRepoFilter;
import org.febit.libci.platform.console.model.git.GitWebhookFilter;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.GitWebhookRepo;
import org.febit.libci.platform.console.service.GitInstanceCache;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GiteaWebhookServiceTest {

    private static final Long INSTANCE_ID = 9101L;

    private static final Long PROJECT_ID = 7L;

    private static final Long WEBHOOK_ID = 21L;

    private static final String INBOUND_URL = "https://libci.example/api/v1/gitea/webhook";

    private static final String INBOUND_TOKEN = "inbound-token";

    private static final String EXPECTED_AUTHORIZATION = "Bearer " + INBOUND_TOKEN;

    private static final List<String> WEBHOOK_EVENTS = List.of(
            "push", "create", "delete", "pull_request", "pull_request_sync"
    );

    private static final int WEBHOOK_PAGE_SIZE = 50;

    @Mock
    private GitInstanceCache gitInstanceCache;
    @Mock
    private GitWebhookRepo gitWebhookRepo;
    @Mock
    private GitRepoRepo gitRepoRepo;
    @Mock
    private GiteaWebhookApi webhookApi;
    @Mock
    private SiteProps siteProps;

    @InjectMocks
    private GiteaWebhookService service;

    private static GiteaWebhookTargetForm form() {
        var form = new GiteaWebhookTargetForm();
        form.setGitInstanceId(INSTANCE_ID);
        form.setOwner("acme");
        form.setRepo("demo");
        return form;
    }

    private static GiteaHook webhook(Long id, String url, String authorizationHeader) {
        return webhook(id, url, authorizationHeader, List.of("push"));
    }

    private static GiteaHook webhook(
            Long id, String url, @Nullable String authorizationHeader, List<String> events
    ) {
        return new GiteaHook(id, "gitea", "libci-auto", true, events,
                url == null ? null : Map.of("url", url, "content_type", "json"),
                SecretString.ofNullable(authorizationHeader), null, null, null);
    }

    private static List<GiteaHook> unrelatedWebhooks(int size) {
        var webhooks = new ArrayList<GiteaHook>(size);
        for (int i = 0; i < size; i++) {
            webhooks.add(webhook((long) i, "https://other.example/webhook-" + i, "Bearer x"));
        }
        return webhooks;
    }

    @BeforeEach
    void stubInstanceAndWebhook() {
        when(gitInstanceCache.apiBaseUrl(INSTANCE_ID)).thenReturn("https://gitea.example");
        var repo = new GitRepoPO();
        repo.setId(31L);
        repo.setProjectId(PROJECT_ID);
        repo.setPath("acme/demo");
        when(gitRepoRepo.list(any(GitRepoFilter.class))).thenReturn(List.of(repo));
        var po = new GitWebhookPO();
        po.setId(WEBHOOK_ID);
        po.setEnabled(true);
        when(gitWebhookRepo.list(any(GitWebhookFilter.class))).thenReturn(List.of(po));

        when(siteProps.webhookUrl()).thenReturn(INBOUND_URL);
        when(gitWebhookRepo.tokenOf(WEBHOOK_ID)).thenReturn(GitWebhookToken.builder()
                .repoId(9999L)
                .token(SecretString.of(INBOUND_TOKEN))
                .tokenExpiresAt(Instant.parse("2026-01-01T00:10:00Z"))
                .build());
    }

    private void stubListing(GiteaHook... webhooks) {
        when(webhookApi.list(any(), any())).thenReturn(
                IResponse.ok(Page.of(1, 50, webhooks.length, List.of(webhooks))));
    }

    @Test
    void inspectWebhooksRejectsMissingGitRepo() {
        when(gitRepoRepo.list(any(GitRepoFilter.class))).thenReturn(List.of());

        assertThrows(RuntimeException.class, () -> service.inspect(SecretString.of("user-token"), PROJECT_ID, form()));
    }

    @Test
    void inspectWebhooksProjectsUrlFromConfig() {
        stubListing(webhook(1L, INBOUND_URL, EXPECTED_AUTHORIZATION), webhook(2L, null, null));

        var vos = service.inspect(SecretString.of("user-token"), PROJECT_ID, form());

        assertThat(vos).hasSize(2);
        assertEquals(1L, vos.get(0).getId());
        assertEquals(INBOUND_URL, vos.get(0).getUrl());
        assertThat(vos.get(0).getEvents()).containsExactly("push");
        assertNull(vos.get(1).getUrl());
    }

    @Test
    void inspectWebhooksToleratesEmptyResponse() {
        when(webhookApi.list(any(), any())).thenReturn(IResponse.ok(null));

        assertThat(service.inspect(SecretString.of("user-token"), PROJECT_ID, form())).isEmpty();
    }

    @Test
    void inspectWebhooksPropagatesUpstreamFailure() {
        when(webhookApi.list(any(), any())).thenReturn(IResponse.failed(403, "FORBIDDEN", "denied"));

        assertThrows(RuntimeException.class, () -> service.inspect(SecretString.of("user-token"), PROJECT_ID, form()));
    }

    @Test
    void registerCreatesHookPointingAtInboundUrl() {
        stubListing();
        when(webhookApi.create(any(), any())).thenReturn(IResponse.ok(webhook(1L, INBOUND_URL, null)));

        service.reconcile(PROJECT_ID, SecretString.of("user-token"), form());

        var createForm = ArgumentCaptor.forClass(GiteaHookCreateForm.class);
        verify(webhookApi).create(any(), createForm.capture());
        assertEquals("gitea", createForm.getValue().type());
        assertEquals("libci-auto", createForm.getValue().name());
        assertThat(createForm.getValue().events()).containsExactlyElementsOf(WEBHOOK_EVENTS);
        assertTrue(createForm.getValue().active());
        assertEquals(EXPECTED_AUTHORIZATION, createForm.getValue().authorizationHeader().reveal());
        assertThat(createForm.getValue().config())
                .containsEntry("url", INBOUND_URL)
                .containsEntry("content_type", "json")
                .containsEntry("http_method", "post");
        verify(webhookApi, never()).patch(any(), anyLong(), any());
    }

    @TableTest("""
            Scenario                          | localName | expectName
            named subscription keeps its name | ci-main   | ci-main
            null name falls back              |           | libci-auto
            blank name falls back             | "   "     | libci-auto
            """)
    void webhookNamePrefersLocalSubscription(@Nullable String localName, String expectName) {
        var po = new GitWebhookPO();
        po.setId(WEBHOOK_ID);
        po.setEnabled(true);
        po.setName(localName);
        when(gitWebhookRepo.list(any(GitWebhookFilter.class))).thenReturn(List.of(po));
        stubListing();
        when(webhookApi.create(any(), any())).thenReturn(IResponse.ok(webhook(1L, INBOUND_URL, null)));

        service.reconcile(PROJECT_ID, SecretString.of("user-token"), form());

        var createForm = ArgumentCaptor.forClass(GiteaHookCreateForm.class);
        verify(webhookApi).create(any(), createForm.capture());
        assertThat(createForm.getValue().name()).as("localName=%s", localName).isEqualTo(expectName);
    }

    @Test
    void registerPatchesWhenLocalWebhookNameChanged() {
        var po = new GitWebhookPO();
        po.setId(WEBHOOK_ID);
        po.setEnabled(true);
        po.setName("ci-main");
        when(gitWebhookRepo.list(any(GitWebhookFilter.class))).thenReturn(List.of(po));
        stubListing(webhook(5L, INBOUND_URL, EXPECTED_AUTHORIZATION, WEBHOOK_EVENTS));
        when(webhookApi.patch(any(), anyLong(), any())).thenReturn(IResponse.ok(webhook(5L, INBOUND_URL, null)));

        service.reconcile(PROJECT_ID, SecretString.of("user-token"), form());

        var editForm = ArgumentCaptor.forClass(GiteaHookEditForm.class);
        verify(webhookApi).patch(any(), ArgumentMatchers.eq(5L), editForm.capture());
        assertThat(editForm.getValue().name()).isEqualTo("ci-main");
    }

    @Test
    void registerSkipsWhenHookAlreadyMatchesInboundUrlAndToken() {
        stubListing(webhook(5L, INBOUND_URL, EXPECTED_AUTHORIZATION, WEBHOOK_EVENTS));

        service.reconcile(PROJECT_ID, SecretString.of("user-token"), form());

        verify(webhookApi, never()).create(any(), any());
        verify(webhookApi, never()).patch(any(), anyLong(), any());
    }

    @Test
    void registerPatchesWhenHookSubscribesFewerEvents() {
        stubListing(webhook(5L, INBOUND_URL, EXPECTED_AUTHORIZATION, List.of("push")));
        when(webhookApi.patch(any(), anyLong(), any())).thenReturn(IResponse.ok(webhook(5L, INBOUND_URL, null)));

        service.reconcile(PROJECT_ID, SecretString.of("user-token"), form());

        var editForm = ArgumentCaptor.forClass(GiteaHookEditForm.class);
        verify(webhookApi).patch(any(), ArgumentMatchers.eq(5L), editForm.capture());
        assertThat(editForm.getValue().events()).containsExactlyElementsOf(WEBHOOK_EVENTS);
        verify(webhookApi, never()).create(any(), any());
    }

    @Test
    void registerKeepsHookSubscribingExtraEvents() {
        var events = new ArrayList<>(WEBHOOK_EVENTS);
        events.add("release");
        stubListing(webhook(5L, INBOUND_URL, EXPECTED_AUTHORIZATION, events));

        service.reconcile(PROJECT_ID, SecretString.of("user-token"), form());

        verify(webhookApi, never()).patch(any(), anyLong(), any());
    }

    @Test
    void registerPatchesWhenInboundTokenRotated() {
        stubListing(webhook(5L, INBOUND_URL, "Bearer old-token"));
        when(webhookApi.patch(any(), anyLong(), any())).thenReturn(IResponse.ok(webhook(5L, INBOUND_URL, null)));

        service.reconcile(PROJECT_ID, SecretString.of("user-token"), form());

        var editForm = ArgumentCaptor.forClass(GiteaHookEditForm.class);
        verify(webhookApi).patch(any(), ArgumentMatchers.eq(5L), editForm.capture());
        assertEquals(EXPECTED_AUTHORIZATION, editForm.getValue().authorizationHeader().reveal());
        assertThat(editForm.getValue().config()).containsEntry("url", INBOUND_URL);
        assertThat(editForm.getValue().events()).containsExactlyElementsOf(WEBHOOK_EVENTS);
        verify(webhookApi, never()).create(any(), any());
    }

    @Test
    void registerIgnoresHooksWithoutConfigOrId() {
        stubListing(
                webhook(1L, "https://other.example/webhook", "Bearer x"),
                new GiteaHook(null, "gitea", "libci-auto", true, List.of("push"),
                        Map.of("url", INBOUND_URL), SecretString.of("Bearer x"), null, null, null),
                new GiteaHook(2L, "gitea", "libci-auto", true, List.of("push"),
                        null, SecretString.of("Bearer x"), null, null, null));
        when(webhookApi.create(any(), any())).thenReturn(IResponse.ok(webhook(3L, INBOUND_URL, null)));

        service.reconcile(PROJECT_ID, SecretString.of("user-token"), form());

        verify(webhookApi).create(any(), any());
    }

    @Test
    void registerPropagatesCreateFailure() {
        stubListing();
        when(webhookApi.create(any(), any())).thenReturn(IResponse.failed(500, "INTERNAL", "boom"));

        assertThrows(RuntimeException.class, () -> service.reconcile(PROJECT_ID, SecretString.of("user-token"), form()));
    }

    @Test
    void registerQueriesHooksWithInboundUrlMatching() {
        stubListing(webhook(5L, INBOUND_URL, EXPECTED_AUTHORIZATION, WEBHOOK_EVENTS));

        assertDoesNotThrow(() -> service.reconcile(PROJECT_ID, SecretString.of("user-token"), form()));

        var subject = ArgumentCaptor.forClass(GiteaRepoSubject.class);
        verify(webhookApi).list(subject.capture(), any());
        assertEquals("acme", subject.getValue().owner());
        assertEquals("demo", subject.getValue().repo());
    }

    @Test
    void inspectWebhooksKeepsHookFieldsUnmappedFromConfig() {
        stubListing(webhook(7L, INBOUND_URL, EXPECTED_AUTHORIZATION));

        List<GiteaWebhookVO> vos = service.inspect(SecretString.of("user-token"), PROJECT_ID, form());

        assertEquals("libci-auto", vos.get(0).getName());
        assertTrue(vos.get(0).getActive());
    }

    @Test
    void registerFindsHookOnLaterPage() {
        when(webhookApi.list(any(), ArgumentMatchers.argThat((Pagination p) -> p != null && p.getPage() == 1)))
                .thenReturn(IResponse.ok(Page.of(1, WEBHOOK_PAGE_SIZE,
                        WEBHOOK_PAGE_SIZE + 1, unrelatedWebhooks(WEBHOOK_PAGE_SIZE))));
        when(webhookApi.list(any(), ArgumentMatchers.argThat((Pagination p) -> p != null && p.getPage() == 2)))
                .thenReturn(IResponse.ok(Page.of(2, WEBHOOK_PAGE_SIZE, WEBHOOK_PAGE_SIZE + 1,
                        List.of(webhook(99L, INBOUND_URL, EXPECTED_AUTHORIZATION, WEBHOOK_EVENTS)))));

        service.reconcile(PROJECT_ID, SecretString.of("user-token"), form());

        verify(webhookApi, never()).create(any(), any());
        verify(webhookApi, never()).patch(any(), anyLong(), any());
        verify(webhookApi).list(any(), ArgumentMatchers.argThat((Pagination p) -> p != null && p.getPage() == 2));
    }

    @Test
    void inspectWebhooksWalksEveryPage() {
        when(webhookApi.list(any(), ArgumentMatchers.argThat((Pagination p) -> p != null && p.getPage() == 1)))
                .thenReturn(IResponse.ok(Page.of(1, WEBHOOK_PAGE_SIZE,
                        WEBHOOK_PAGE_SIZE + 1, unrelatedWebhooks(WEBHOOK_PAGE_SIZE))));
        when(webhookApi.list(any(), ArgumentMatchers.argThat((Pagination p) -> p != null && p.getPage() == 2)))
                .thenReturn(IResponse.ok(Page.of(2, WEBHOOK_PAGE_SIZE, WEBHOOK_PAGE_SIZE + 1,
                        List.of(webhook(99L, INBOUND_URL, EXPECTED_AUTHORIZATION)))));

        var vos = service.inspect(SecretString.of("user-token"), PROJECT_ID, form());

        assertThat(vos).hasSize(WEBHOOK_PAGE_SIZE + 1);
    }
}
