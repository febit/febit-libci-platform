/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.service;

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

import org.febit.libci.platform.clients.gitlab.GitLabTokenType;
import org.febit.libci.platform.clients.gitlab.GitLabWebhookApi;
import org.febit.libci.platform.clients.gitlab.model.GitLabHook;
import org.febit.libci.platform.clients.gitlab.model.GitLabHookForm;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectSubject;
import org.febit.libci.platform.common.domain.auth.GitWebhookToken;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.config.SiteProps;
import org.febit.libci.platform.console.gitlab.model.GitLabWebhookTargetForm;
import org.febit.libci.platform.console.gitlab.model.GitLabWebhookVO;
import org.febit.libci.platform.console.model.git.GitRepoFilter;
import org.febit.libci.platform.console.model.git.GitWebhookFilter;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.GitWebhookRepo;
import org.febit.libci.platform.console.service.GitInstanceCache;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GitLabWebhookServiceTest {

    private static final Long INSTANCE_ID = 9101L;
    private static final Long PROJECT_ID = 7L;
    private static final Long WEBHOOK_ID = 21L;
    private static final String INBOUND_URL = "https://libci.example/api/v1/gitlab/webhook";
    private static final String INBOUND_TOKEN = "gitlab-inbound-token";
    private static final String WEBHOOK_NAME = "libci-auto";
    private static final String LOCAL_WEBHOOK_NAME = "ci-main";

    @Mock
    private GitInstanceCache gitInstanceCache;
    @Mock
    private GitWebhookRepo gitWebhookRepo;
    @Mock
    private GitRepoRepo gitRepoRepo;
    @Mock
    private GitLabWebhookApi webhookApi;
    @Mock
    private SiteProps siteProps;

    @InjectMocks
    private GitLabWebhookService service;

    private static GitLabWebhookTargetForm form() {
        var form = new GitLabWebhookTargetForm();
        form.setGitInstanceId(INSTANCE_ID);
        form.setProject("acme/demo");
        return form;
    }

    private static GitLabHook hook(Long id, String url) {
        return hook(id, WEBHOOK_NAME, url);
    }

    private static GitLabHook hook(Long id, String name, String url) {
        return new GitLabHook(id, url, name, 42L, true, true, null, null, true, true, null,
                null, null, null, true, null, null);
    }

    private static Page<GitLabHook> page() {
        return Page.of(1, 50, 0, List.of());
    }

    @BeforeEach
    void stubInstanceAndWebhook() {
        when(gitInstanceCache.apiBaseUrl(INSTANCE_ID)).thenReturn("https://gitlab.example");
        var repo = new GitRepoPO();
        repo.setId(31L);
        repo.setProjectId(PROJECT_ID);
        repo.setPath("acme/demo");
        when(gitRepoRepo.list(any(GitRepoFilter.class))).thenReturn(List.of(repo));
        var po = new GitWebhookPO();
        po.setId(WEBHOOK_ID);
        po.setEnabled(true);
        po.setName(LOCAL_WEBHOOK_NAME);
        when(gitWebhookRepo.list(any(GitWebhookFilter.class))).thenReturn(List.of(po));
        when(gitWebhookRepo.tokenOf(WEBHOOK_ID)).thenReturn(
                GitWebhookToken.builder().repoId(31L).token(SecretString.of(INBOUND_TOKEN)).build()
        );
        when(siteProps.gitlabWebhookUrl()).thenReturn(INBOUND_URL);
        when(webhookApi.list(any(GitLabProjectSubject.class), any(Pagination.class)))
                .thenReturn(IResponse.ok(page()));
        when(webhookApi.create(any(GitLabProjectSubject.class), any(GitLabHookForm.class)))
                .thenReturn(IResponse.ok(hook(6L, INBOUND_URL)));
        when(webhookApi.update(any(GitLabProjectSubject.class), anyLong(), any(GitLabHookForm.class)))
                .thenReturn(IResponse.ok(hook(5L, INBOUND_URL)));
    }

    @Test
    void createsHookWhenMissing() {
        var token = SecretString.of("delegate-token");

        service.reconcile(PROJECT_ID, token, form());

        var captor = ArgumentCaptor.forClass(GitLabHookForm.class);
        verify(webhookApi).create(any(GitLabProjectSubject.class), captor.capture());
        verify(webhookApi, never()).update(any(GitLabProjectSubject.class), anyLong(), any(GitLabHookForm.class));
        var body = captor.getValue();
        assertEquals(INBOUND_URL, body.url());
        assertEquals(LOCAL_WEBHOOK_NAME, body.name());
        assertEquals(INBOUND_TOKEN, body.token().reveal());
        assertTrue(body.pushEvents());
        assertTrue(body.tagPushEvents());
        assertTrue(body.mergeRequestsEvents());
        assertTrue(body.noteEvents());
        assertTrue(body.enableSslVerification());
    }

    @Test
    void updatesExistingHookToRotateToken() {
        when(webhookApi.list(any(GitLabProjectSubject.class), any(Pagination.class)))
                .thenReturn(IResponse.ok(Page.of(1, 50, 1, List.of(hook(5L, INBOUND_URL)))));

        service.reconcile(PROJECT_ID, SecretString.of("delegate-token"), form());

        var captor = ArgumentCaptor.forClass(GitLabHookForm.class);
        verify(webhookApi).update(any(GitLabProjectSubject.class), ArgumentMatchers.eq(5L),
                captor.capture());
        verify(webhookApi, never()).create(any(), any());
        assertEquals(INBOUND_TOKEN, captor.getValue().token().reveal());
        assertEquals(LOCAL_WEBHOOK_NAME, captor.getValue().name());
    }

    @TableTest("""
            Scenario                          | localName | expectName
            named subscription keeps its name | ci-main   | ci-main
            null name falls back              |           | libci-auto
            blank name falls back             | "   "     | libci-auto
            """)
    void webhookNamePrefersLocalSubscription(String localName, String expectName) {
        var po = new GitWebhookPO();
        po.setId(WEBHOOK_ID);
        po.setEnabled(true);
        po.setName(localName);
        when(gitWebhookRepo.list(any(GitWebhookFilter.class))).thenReturn(List.of(po));

        service.reconcile(PROJECT_ID, SecretString.of("delegate-token"), form());

        var captor = ArgumentCaptor.forClass(GitLabHookForm.class);
        verify(webhookApi).create(any(GitLabProjectSubject.class), captor.capture());
        assertThat(captor.getValue().name()).as("localName=%s", localName).isEqualTo(expectName);
    }

    @Test
    void syncSendsDelegateTokenAsBearer() {
        service.reconcile(PROJECT_ID, SecretString.of("delegate-token"), form());

        var captor = ArgumentCaptor.forClass(GitLabProjectSubject.class);
        verify(webhookApi).create(captor.capture(), any(GitLabHookForm.class));
        assertThat(captor.getValue().tokenType()).isEqualTo(GitLabTokenType.BEARER);
    }

    @Test
    void listMapsHookWithoutSecret() {
        when(webhookApi.list(any(GitLabProjectSubject.class), any(Pagination.class)))
                .thenReturn(IResponse.ok(Page.of(1, 50, 1, List.of(hook(5L, "remote-hook", INBOUND_URL)))));

        List<GitLabWebhookVO> result = service.inspect(
                SecretString.of("delegate-token"), PROJECT_ID, form()
        );

        assertThat(result).hasSize(1);
        assertEquals(5L, result.getFirst().getId());
        assertEquals(INBOUND_URL, result.getFirst().getUrl());
        assertEquals("remote-hook", result.getFirst().getName());
        assertTrue(result.getFirst().getPushEvents());
    }
}
