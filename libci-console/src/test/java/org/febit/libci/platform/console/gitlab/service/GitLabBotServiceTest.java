/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.service;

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

import org.febit.libci.platform.clients.gitlab.GitLabProjectAccessTokenApi;
import org.febit.libci.platform.clients.gitlab.GitLabTokenType;
import org.febit.libci.platform.clients.gitlab.GitLabUserApi;
import org.febit.libci.platform.clients.gitlab.model.GitLabAccessLevel;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectAccessToken;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectAccessTokenCreateForm;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectSubject;
import org.febit.libci.platform.clients.gitlab.model.GitLabUser;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.gitlab.model.GitLabBotRepoForm;
import org.febit.libci.platform.console.service.GitInstanceCache;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GitLabBotServiceTest {

    private static final Long INSTANCE_ID = 9101L;
    private static final Long PROJECT_ID = 7L;
    private static final String TOKEN_NAME = "libci-quick-link-project-7";
    private static final String BOT_USERNAME = "project_7_bot_libci_quick_link_project_7";
    private static final String TOKEN = "glpat-token";
    private static final Instant INSTANT_ISSUED = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant INSTANT_EXPIRES = Instant.parse("2027-01-01T00:00:00Z");

    @Mock
    private GitLabProjectAccessTokenApi tokenApi;
    @Mock
    private GitLabUserApi userApi;
    @Mock
    private GitInstanceCache instanceCache;

    @InjectMocks
    private GitLabBotService service;

    private static GitLabBotRepoForm form() {
        return form(PROJECT_ID, "group/demo");
    }

    private static GitLabBotRepoForm form(long projectId, String projectPath) {
        var form = new GitLabBotRepoForm();
        form.setGitInstanceId(INSTANCE_ID);
        form.setProjectPath(projectPath);
        return form;
    }

    private static GitLabProjectAccessToken token(Long id, String name, boolean revoked) {
        return new GitLabProjectAccessToken(
                id, name, null, revoked, 1L, GitLabAccessLevel.REPORTER, null, null, List.of("read_repository")
        );
    }

    private static Page<GitLabProjectAccessToken> page(GitLabProjectAccessToken... tokens) {
        return Page.of(1, 50, tokens.length, List.of(tokens));
    }

    @BeforeEach
    void stubInstance() {
        when(instanceCache.apiBaseUrl(INSTANCE_ID)).thenReturn("https://gitlab.example");
        when(userApi.getById(any(), anyLong())).thenReturn(IResponse.ok(new GitLabUser(
                2L, BOT_USERNAME, null, null, null, null, null, null, true, null
        )));
    }

    private void mockList(GitLabProjectAccessToken... tokens) {
        when(tokenApi.list(any(), any())).thenReturn(IResponse.ok(page(tokens)));
    }

    @Test
    void issueSendsDelegateTokenAsBearer() {
        mockList();
        when(tokenApi.create(any(), any())).thenReturn(IResponse.ok(
                new GitLabProjectAccessToken(
                        41L, TOKEN_NAME, SecretString.of(TOKEN), false, 2L, GitLabAccessLevel.MAINTAINER,
                        null, null, List.of("api", "write_repository")
                )
        ));

        service.issue(PROJECT_ID, SecretString.of("delegate-token"), form());

        var captor = ArgumentCaptor.forClass(GitLabProjectSubject.class);
        var bodyCaptor = ArgumentCaptor.forClass(GitLabProjectAccessTokenCreateForm.class);
        verify(tokenApi).create(captor.capture(), bodyCaptor.capture());
        assertThat(captor.getValue().tokenType()).isEqualTo(GitLabTokenType.BEARER);
        assertThat(bodyCaptor.getValue().expiresAt())
                .matches("\\d{4}-\\d{2}-\\d{2}")
                .isEqualTo(LocalDate.now().plusYears(1).toString());
    }

    @Test
    void issueRevokesStaleTokenAndCreatesMaintainerToken() {
        mockList(
                token(31L, TOKEN_NAME, false),
                token(32L, "unrelated", false),
                token(33L, TOKEN_NAME, true),
                token(34L, "libci-quick-link-project-7-group/demo", false)
        );
        when(tokenApi.revoke(any(), eq(31L))).thenReturn(IResponse.ok(null));
        when(tokenApi.revoke(any(), eq(34L))).thenReturn(IResponse.ok(null));
        when(tokenApi.create(any(), any())).thenReturn(IResponse.ok(
                new GitLabProjectAccessToken(
                        41L, TOKEN_NAME, SecretString.of(TOKEN), false, 2L, GitLabAccessLevel.MAINTAINER,
                        INSTANT_ISSUED, INSTANT_EXPIRES, List.of("api", "write_repository")
                )
        ));

        var vo = service.issue(PROJECT_ID, SecretString.of("delegate-token"), form());

        assertThat(vo.getUsername()).isEqualTo(BOT_USERNAME);
        assertThat(vo.getToken().reveal()).isEqualTo(TOKEN);
        assertThat(vo.getIssuedAt()).isEqualTo(INSTANT_ISSUED);
        assertThat(vo.getExpiresAt()).isEqualTo(INSTANT_EXPIRES);
        verify(tokenApi).revoke(any(), eq(31L));
        verify(tokenApi).revoke(any(), eq(34L));
        verify(tokenApi, never()).revoke(any(), eq(32L));
        verify(tokenApi, never()).revoke(any(), eq(33L));
        var formCaptor = ArgumentCaptor.forClass(GitLabProjectAccessTokenCreateForm.class);
        verify(tokenApi).create(any(), formCaptor.capture());
        assertThat(formCaptor.getValue().name()).isEqualTo(TOKEN_NAME);
        assertThat(formCaptor.getValue().scopes()).containsExactly("api", "write_repository");
        assertThat(formCaptor.getValue().accessLevel()).isEqualTo(GitLabAccessLevel.MAINTAINER);
    }

    @TableTest("""
            Scenario                    | projectId | projectPath       | expectTokenName
            local id names the token   | 7         | group/demo        | libci-quick-link-project-7
            path never enters the name | 19        | other/nested/path | libci-quick-link-project-19
            """)
    void tokenNameIgnoresProjectPath(long projectId, String projectPath, String expectTokenName) {
        mockList();
        when(tokenApi.create(any(), any())).thenReturn(IResponse.ok(
                new GitLabProjectAccessToken(
                        41L, expectTokenName, SecretString.of(TOKEN), false, 2L, GitLabAccessLevel.MAINTAINER,
                        null, null, List.of("api", "write_repository")
                )
        ));

        service.issue(projectId, SecretString.of("delegate-token"), form(projectId, projectPath));

        var captor = ArgumentCaptor.forClass(GitLabProjectAccessTokenCreateForm.class);
        verify(tokenApi).create(any(), captor.capture());
        assertThat(captor.getValue().name())
                .as("projectId=%s path=%s", projectId, projectPath)
                .isEqualTo(expectTokenName);
    }

    @Test
    void issueFailsWhenUpstreamReturnsNoPlaintextToken() {
        mockList();
        when(tokenApi.create(any(), any())).thenReturn(IResponse.ok(null));

        assertThatThrownBy(() -> service.issue(PROJECT_ID, SecretString.of("delegate-token"), form()))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void issueFailsWhenUpstreamReturnsNoBotUserId() {
        mockList();
        when(tokenApi.create(any(), any())).thenReturn(IResponse.ok(
                new GitLabProjectAccessToken(
                        41L, TOKEN_NAME, SecretString.of(TOKEN), false, null, GitLabAccessLevel.MAINTAINER,
                        null, null, List.of("api", "write_repository")
                )
        ));

        assertThatThrownBy(() -> service.issue(PROJECT_ID, SecretString.of("delegate-token"), form()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("no bot user id");
        verify(userApi, never()).getById(any(), anyLong());
    }

    @Test
    void issueSurfacesUpstreamFailure() {
        mockList();
        when(tokenApi.create(any(), any())).thenReturn(IResponse.failed(403, "FORBIDDEN", "denied"));

        assertThatThrownBy(() -> service.issue(PROJECT_ID, SecretString.of("delegate-token"), form()))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void revokeToleratesNotFoundAndSkipsRevokedTokens() {
        mockList(token(31L, TOKEN_NAME, false), token(33L, TOKEN_NAME, true));
        when(tokenApi.revoke(any(), eq(31L))).thenReturn(IResponse.failed(404, "NOT_FOUND", "gone"));

        assertDoesNotThrow(() -> service.revoke(SecretString.of("delegate-token"), form()));

        verify(tokenApi).revoke(any(), eq(31L));
        verify(tokenApi, never()).revoke(any(), eq(33L));
    }

    @Test
    void revokeSurfacesNonNotFoundFailure() {
        mockList(token(31L, TOKEN_NAME, false));
        when(tokenApi.revoke(any(), eq(31L))).thenReturn(IResponse.failed(500, "INTERNAL", "boom"));

        assertThatThrownBy(() -> service.revoke(SecretString.of("delegate-token"), form()))
                .isInstanceOf(RuntimeException.class);
    }
}
