/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.service;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.clients.gitea.GiteaAdminUserApi;
import org.febit.libci.platform.clients.gitea.GiteaRepoApi;
import org.febit.libci.platform.clients.gitea.GiteaUserTokenApi;
import org.febit.libci.platform.clients.gitea.model.GiteaAccessToken;
import org.febit.libci.platform.clients.gitea.model.GiteaUserCreateForm;
import org.febit.libci.platform.clients.gitea.model.GiteaUserPatchForm;
import org.febit.libci.platform.clients.gitea.model.GiteaUserTokenCreateForm;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.gitea.model.GiteaBotInstanceForm;
import org.febit.libci.platform.console.gitea.model.GiteaBotRepoForm;
import org.febit.libci.platform.console.gitea.model.GiteaBotVO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GiteaBotServiceTest {

    private static final Long INSTANCE_ID = 9101L;

    private static final Long PROJECT_ID = 7L;

    private static final String BOT_USERNAME = "libci-project-7";

    private static final String TOKEN_NAME = "libci-quick-link";

    private static final String BOT_EMAIL_SUFFIX = "@bot.example";

    private static final String ADMIN_TOKEN = "admin-token";

    private static final String PAT = "pat-token";

    @Mock
    private GiteaQuickLinkResolver resolver;
    @Mock
    private GiteaAdminUserApi adminUserApi;
    @Mock
    private GiteaUserTokenApi userTokenApi;
    @Mock
    private GiteaRepoApi repoApi;

    @InjectMocks
    private GiteaBotService service;

    private static GiteaBotInstanceForm instanceForm() {
        var form = new GiteaBotInstanceForm();
        form.setGitInstanceId(INSTANCE_ID);
        return form;
    }

    private static GiteaBotRepoForm form() {
        return form("acme", "demo");
    }

    private static GiteaBotRepoForm form(String owner, String repo) {
        var form = new GiteaBotRepoForm();
        form.setGitInstanceId(INSTANCE_ID);
        form.setOwner(owner);
        form.setRepo(repo);
        return form;
    }

    private static GiteaAccessToken token(Long id, String name) {
        return new GiteaAccessToken(id, name, SecretString.of(PAT), null, null, null, null);
    }

    private static Page<GiteaAccessToken> page(GiteaAccessToken... tokens) {
        return Page.of(1, 50, tokens.length, List.of(tokens));
    }

    @BeforeEach
    void stubResolver() {
        when(resolver.require(INSTANCE_ID))
                .thenReturn(new GiteaQuickLinkResolver.Context("https://gitea.example", "https://gitea.example", null));
        when(resolver.requireBot(any(), eq(PROJECT_ID)))
                .thenReturn(new GiteaQuickLinkResolver.BotAccess(
                        BOT_USERNAME, BOT_EMAIL_SUFFIX, SecretString.of(ADMIN_TOKEN)));
    }

    private void mockListResponse(GiteaAccessToken... tokens) {
        when(userTokenApi.list(any(), anyString(), any())).thenReturn(IResponse.ok(page(tokens)));
    }

    private void stubSuccessfulCreation() {
        when(adminUserApi.create(any(), any())).thenReturn(IResponse.ok(null));
        mockListResponse();
        when(userTokenApi.create(any(), anyString(), any())).thenReturn(IResponse.ok(token(9L, "created")));
    }

    @TableTest("""
            Scenario                      | projectId | owner  | repo   | expectTokenName
            token name is platform scoped | 7         | acme   | demo   | libci-quick-link
            path never enters the name    | 19        | other  | nested | libci-quick-link
            """)
    void tokenNameNeverRepeatsProjectOrPath(long projectId, String owner, String repo, String expectTokenName) {
        when(resolver.requireBot(any(), eq(projectId))).thenReturn(new GiteaQuickLinkResolver.BotAccess(
                "libci-project-" + projectId, BOT_EMAIL_SUFFIX, SecretString.of(ADMIN_TOKEN)
        ));
        stubSuccessfulCreation();

        service.issue(projectId, instanceForm());

        var captor = ArgumentCaptor.forClass(GiteaUserTokenCreateForm.class);
        verify(userTokenApi).create(any(), anyString(), captor.capture());
        assertThat(captor.getValue().name())
                .as("projectId=%s owner=%s repo=%s", projectId, owner, repo)
                .isEqualTo(expectTokenName);
    }

    @Test
    void issueBotCreatesUserAndIssuesScopedToken() {
        stubSuccessfulCreation();

        var vo = service.issue(PROJECT_ID, instanceForm());

        assertEquals(BOT_USERNAME, vo.getUsername());
        assertEquals(PAT, vo.getToken().reveal());

        var createForm = ArgumentCaptor.forClass(GiteaUserCreateForm.class);
        verify(adminUserApi).create(any(), createForm.capture());
        assertEquals(BOT_USERNAME, createForm.getValue().username());
        assertEquals(BOT_USERNAME + BOT_EMAIL_SUFFIX, createForm.getValue().email());
        assertThat(createForm.getValue().password().reveal()).isNotBlank();
        assertFalse(createForm.getValue().mustChangePassword());
        assertFalse(createForm.getValue().restricted());
        assertFalse(createForm.getValue().sendNotify());

        var tokenForm = ArgumentCaptor.forClass(GiteaUserTokenCreateForm.class);
        verify(userTokenApi).create(any(), eq(BOT_USERNAME), tokenForm.capture());
        assertEquals(TOKEN_NAME, tokenForm.getValue().name());
        assertThat(tokenForm.getValue().scopes()).containsExactly("read:repository");

        verify(adminUserApi, never()).patch(any(), anyString(), any());
    }

    @Test
    void issueBotEnablesExistingUserWhenCreateFails() {
        when(adminUserApi.create(any(), any())).thenReturn(
                IResponse.failed(422, "USER_ALREADY_EXISTS", "exists"));
        when(adminUserApi.patch(any(), anyString(), any())).thenReturn(IResponse.ok(null));
        mockListResponse();
        when(userTokenApi.create(any(), anyString(), any())).thenReturn(IResponse.ok(token(9L, "created")));

        var vo = service.issue(PROJECT_ID, instanceForm());

        assertEquals(PAT, vo.getToken().reveal());
        var patchForm = ArgumentCaptor.forClass(GiteaUserPatchForm.class);
        verify(adminUserApi).patch(any(), eq(BOT_USERNAME), patchForm.capture());
        assertTrue(patchForm.getValue().active());
        assertFalse(patchForm.getValue().prohibitLogin());
        assertEquals(0L, patchForm.getValue().sourceId());
        assertThat(patchForm.getValue().password().reveal()).isNotBlank();
    }

    @Test
    void issueBotFailsWhenEnableAlsoFails() {
        when(adminUserApi.create(any(), any())).thenReturn(
                IResponse.failed(422, "USER_ALREADY_EXISTS", "exists"));
        when(adminUserApi.patch(any(), anyString(), any())).thenReturn(
                IResponse.failed(500, "INTERNAL", "boom"));

        assertThatThrownBy(() -> service.issue(PROJECT_ID, instanceForm()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Gitea request failed");

        verify(userTokenApi, never()).create(any(), anyString(), any());
    }

    @Test
    void issueBotFailsWhenTokenIsMissing() {
        when(adminUserApi.create(any(), any())).thenReturn(IResponse.ok(null));
        mockListResponse();
        when(userTokenApi.create(any(), anyString(), any())).thenReturn(IResponse.ok(null));

        assertThatThrownBy(() -> service.issue(PROJECT_ID, instanceForm()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("no token");
    }

    @Test
    void issueBotRevokesStaleTokenWithSameName() {
        when(adminUserApi.create(any(), any())).thenReturn(IResponse.ok(null));
        mockListResponse(
                token(31L, TOKEN_NAME),
                token(32L, "unrelated"));
        when(userTokenApi.delete(any(), anyString(), anyString())).thenReturn(IResponse.ok(null));
        when(userTokenApi.create(any(), anyString(), any())).thenReturn(IResponse.ok(token(9L, "created")));

        service.issue(PROJECT_ID, instanceForm());

        verify(userTokenApi, times(1)).delete(any(), anyString(), eq("31"));
    }

    @Test
    void issueBotRevokesLegacyNamedTokens() {
        when(adminUserApi.create(any(), any())).thenReturn(IResponse.ok(null));
        mockListResponse(
                token(31L, "libci-quick-link-project-7-acme/demo"),
                token(32L, "unrelated"));
        when(userTokenApi.delete(any(), anyString(), anyString())).thenReturn(IResponse.ok(null));
        when(userTokenApi.create(any(), anyString(), any())).thenReturn(IResponse.ok(token(9L, "created")));

        service.issue(PROJECT_ID, instanceForm());

        verify(userTokenApi).delete(any(), anyString(), eq("31"));
        verify(userTokenApi, never()).delete(any(), anyString(), eq("32"));
    }

    @Test
    void issueBotToleratesNotFoundWhenRevokingStaleToken() {
        when(adminUserApi.create(any(), any())).thenReturn(IResponse.ok(null));
        mockListResponse(token(31L, TOKEN_NAME));
        when(userTokenApi.delete(any(), anyString(), anyString())).thenReturn(
                IResponse.failed(404, "NOT_FOUND", "gone"));
        when(userTokenApi.create(any(), anyString(), any())).thenReturn(IResponse.ok(token(9L, "created")));

        assertDoesNotThrow(() -> service.issue(PROJECT_ID, instanceForm()));
    }

    @Test
    void listWithoutRowsIsTreatedAsEmpty() {
        when(adminUserApi.create(any(), any())).thenReturn(IResponse.ok(null));
        when(userTokenApi.list(any(), anyString(), any())).thenReturn(IResponse.ok(null));
        when(userTokenApi.create(any(), anyString(), any())).thenReturn(IResponse.ok(token(9L, "created")));

        assertDoesNotThrow(() -> service.issue(PROJECT_ID, instanceForm()));
    }

    @Test
    void addGrantsReadPermission() {
        when(repoApi.addCollaborator(any(), anyString(), any())).thenReturn(IResponse.ok(null));

        assertDoesNotThrow(() -> service.add(
                PROJECT_ID, SecretString.of("user-token"), form()));

        verify(repoApi).addCollaborator(any(), eq(BOT_USERNAME), any());
    }

    @Test
    void addPropagatesUpstreamFailure() {
        when(repoApi.addCollaborator(any(), anyString(), any())).thenReturn(
                IResponse.failed(403, "FORBIDDEN", "denied"));

        assertThrows(RuntimeException.class,
                () -> service.add(PROJECT_ID, SecretString.of("user-token"), form()));
    }

    @Test
    void removeIgnoresFailure() {
        when(repoApi.removeCollaborator(any(), anyString())).thenReturn(
                IResponse.failed(404, "NOT_FOUND", "not a collaborator"));

        assertDoesNotThrow(() -> service.remove(
                PROJECT_ID, SecretString.of("user-token"), form()));
    }

    @Test
    void removePropagatesNonNotFoundFailure() {
        when(repoApi.removeCollaborator(any(), anyString())).thenReturn(
                IResponse.failed(500, "INTERNAL", "boom"));

        assertThrows(RuntimeException.class, () -> service.remove(
                PROJECT_ID, SecretString.of("user-token"), form()));
    }

    @Test
    void revokeBotPatchesAndRevokesEveryToken() {
        when(adminUserApi.patch(any(), anyString(), any())).thenReturn(IResponse.ok(null));
        mockListResponse(token(41L, "a"), token(42L, "b"));
        when(userTokenApi.delete(any(), anyString(), anyString())).thenReturn(IResponse.ok(null));

        service.revoke(PROJECT_ID, INSTANCE_ID);

        var patchForm = ArgumentCaptor.forClass(GiteaUserPatchForm.class);
        verify(adminUserApi).patch(any(), eq(BOT_USERNAME), patchForm.capture());
        assertFalse(patchForm.getValue().active());
        assertTrue(patchForm.getValue().prohibitLogin());
        assertEquals(0L, patchForm.getValue().sourceId());

        verify(userTokenApi).delete(any(), eq(BOT_USERNAME), eq("41"));
        verify(userTokenApi).delete(any(), eq(BOT_USERNAME), eq("42"));
    }

    @Test
    void revokeBotPropagatesPatchFailure() {
        when(adminUserApi.patch(any(), anyString(), any())).thenReturn(
                IResponse.failed(500, "INTERNAL", "boom"));

        assertThrows(RuntimeException.class, () -> service.revoke(PROJECT_ID, INSTANCE_ID));

        verify(userTokenApi, never()).delete(any(), anyString(), anyString());
    }

    @Test
    void revokeBotSkipsTokensWithoutId() {
        when(adminUserApi.patch(any(), anyString(), any())).thenReturn(IResponse.ok(null));
        mockListResponse(token(null, "no-id"));

        assertDoesNotThrow(() -> service.revoke(PROJECT_ID, INSTANCE_ID));

        verify(userTokenApi, never()).delete(any(), anyString(), anyString());
    }

    @Test
    void revokeBotStopsWhenRevokeKeepsFailing() {
        when(adminUserApi.patch(any(), anyString(), any())).thenReturn(IResponse.ok(null));
        mockListResponse(token(51L, "stubborn"));
        when(userTokenApi.delete(any(), anyString(), anyString())).thenReturn(
                IResponse.failed(500, "INTERNAL", "boom"));

        assertDoesNotThrow(() -> service.revoke(PROJECT_ID, INSTANCE_ID));

        verify(userTokenApi, times(1)).delete(any(), anyString(), anyString());
    }

    @Test
    void botVoIsReturnedWithUsernameAndToken() {
        stubSuccessfulCreation();

        GiteaBotVO vo = service.issue(PROJECT_ID, instanceForm());

        assertThat(vo.getUsername()).isNotBlank();
        assertThat(vo.getToken().reveal()).isNotBlank();
        assertThat(vo.getIssuedAt()).isNotNull();
        assertThat(vo.getExpiresAt()).isNull();
    }
}
