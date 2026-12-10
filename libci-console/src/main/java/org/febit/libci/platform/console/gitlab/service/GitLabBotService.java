/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.service;

import org.febit.lang.protocol.Pagination;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.clients.gitlab.GitLabProjectAccessTokenApi;
import org.febit.libci.platform.clients.gitlab.GitLabUserApi;
import org.febit.libci.platform.clients.gitlab.model.GitLabAccessLevel;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectAccessToken;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectAccessTokenCreateForm;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectSubject;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.gitlab.model.GitLabBotRepoForm;
import org.febit.libci.platform.console.gitlab.model.GitLabBotVO;
import org.febit.libci.platform.console.service.GitInstanceCache;
import org.febit.libci.platform.console.util.GitLabErrors;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class GitLabBotService {

    private static final String TOKEN_NAME_PREFIX = "libci-quick-link-project-";
    private static final List<String> BOT_SCOPES = List.of("api", "write_repository");
    private static final int TOKEN_SCAN_SIZE = 50;

    private final GitLabProjectAccessTokenApi tokenApi;
    private final GitLabUserApi userApi;
    private final GitInstanceCache instanceCache;

    public GitLabBotVO issue(Long projectId, SecretString delegateToken, GitLabBotRepoForm form) {
        var subject = subject(form.getGitInstanceId(), delegateToken, form.getProjectPath());
        var tokenName = tokenName(projectId);
        revokePlatformTokens(subject);

        var body = GitLabProjectAccessTokenCreateForm.builder()
                .name(tokenName)
                .scopes(BOT_SCOPES)
                .accessLevel(GitLabAccessLevel.MAINTAINER)
                .expiresAt(LocalDate.now().plusYears(1).format(DateTimeFormatter.ISO_LOCAL_DATE))
                .build();
        var response = tokenApi.create(subject, body);
        GitLabErrors.ofDelegate(response.getStatus()).failedFrom(response, "issue project access token");
        var payload = response.getData();
        var plaintext = payload == null ? null : payload.token();
        if (plaintext == null || plaintext.isBlank()) {
            log.error(
                    "[GitLab] Empty project access token: project={} name={} status={} code={} message={}",
                    form.getProjectPath(), tokenName, response.getStatus(), response.getCode(), response.getMessage()
            );
            throw GitLabErrors.GITLAB_REQUEST_FAILED.exception(
                    "GitLab returned no token for project {0} (HTTP {1})",
                    form.getProjectPath(), response.getStatus()
            );
        }
        var userId = payload.userId();
        if (userId == null) {
            log.error(
                    "[GitLab] Empty project access token user id: project={} name={} status={}",
                    form.getProjectPath(), tokenName, response.getStatus()
            );
            throw GitLabErrors.GITLAB_REQUEST_FAILED.exception(
                    "GitLab returned no bot user id for project {0} (HTTP {1})",
                    form.getProjectPath(), response.getStatus()
            );
        }
        var botResponse = userApi.getById(subject, userId);
        GitLabErrors.ofDelegate(botResponse.getStatus()).failedFrom(botResponse, "get project access token bot user");
        var botUser = botResponse.getData();
        var username = botUser == null ? null : botUser.username();
        if (username == null || username.isBlank()) {
            log.error(
                    "[GitLab] Empty project access token bot username: project={} name={} userId={}",
                    form.getProjectPath(), tokenName, userId
            );
            throw GitLabErrors.GITLAB_REQUEST_FAILED.exception(
                    "GitLab returned no bot username for project {0}", form.getProjectPath()
            );
        }
        var vo = new GitLabBotVO();
        vo.setUsername(username);
        vo.setToken(plaintext);
        vo.setIssuedAt(payload.createdAt());
        vo.setExpiresAt(payload.expiresAt());
        return vo;
    }

    public void revoke(SecretString delegateToken, GitLabBotRepoForm form) {
        var subject = subject(form.getGitInstanceId(), delegateToken, form.getProjectPath());
        revokePlatformTokens(subject);
    }

    private void revokePlatformTokens(GitLabProjectSubject subject) {
        for (var token : listTokens(subject)) {
            if (token.id() == null || token.name() == null || !token.name().startsWith(TOKEN_NAME_PREFIX)
                    || Boolean.TRUE.equals(token.revoked())) {
                continue;
            }
            var response = tokenApi.revoke(subject, token.id());
            if (!response.isFailedWithStatus(HttpStatus.NOT_FOUND.value())) {
                GitLabErrors.ofDelegate(response.getStatus()).failedFrom(response, "revoke stale project access token");
                log.info(
                        "[GitLab] Revoked stale project access token: project={} name={}",
                        subject.project(), token.name()
                );
            }
        }
    }

    private List<GitLabProjectAccessToken> listTokens(GitLabProjectSubject subject) {
        var response = tokenApi.list(subject, Pagination.of(1, TOKEN_SCAN_SIZE));
        GitLabErrors.ofDelegate(response.getStatus()).failedFrom(response, "list project access tokens");
        var data = response.getData();
        return data == null || data.getRows() == null ? List.of() : data.getRows();
    }

    private GitLabProjectSubject subject(Long gitInstanceId, SecretString delegateToken, String projectPath) {
        return GitLabProjectSubject.builder()
                .baseUrl(instanceCache.apiBaseUrl(gitInstanceId))
                .bearerToken(delegateToken)
                .project(projectPath)
                .build();
    }

    private static String tokenName(Long projectId) {
        return TOKEN_NAME_PREFIX + projectId;
    }
}
