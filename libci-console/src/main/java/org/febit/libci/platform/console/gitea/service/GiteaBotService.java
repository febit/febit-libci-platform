/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.service;

import org.febit.lang.protocol.Pagination;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.clients.gitea.GiteaAdminUserApi;
import org.febit.libci.platform.clients.gitea.GiteaRepoApi;
import org.febit.libci.platform.clients.gitea.GiteaUserTokenApi;
import org.febit.libci.platform.clients.gitea.model.GiteaAccessToken;
import org.febit.libci.platform.clients.gitea.model.GiteaBaseSubject;
import org.febit.libci.platform.clients.gitea.model.GiteaCollaboratorForm;
import org.febit.libci.platform.clients.gitea.model.GiteaRepoSubject;
import org.febit.libci.platform.clients.gitea.model.GiteaUserCreateForm;
import org.febit.libci.platform.clients.gitea.model.GiteaUserPatchForm;
import org.febit.libci.platform.clients.gitea.model.GiteaUserTokenCreateForm;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.gitea.model.GiteaBotInstanceForm;
import org.febit.libci.platform.console.gitea.model.GiteaBotRepoForm;
import org.febit.libci.platform.console.gitea.model.GiteaBotVO;
import org.febit.libci.platform.console.gitea.service.GiteaQuickLinkResolver.BotAccess;
import org.febit.libci.platform.console.gitea.service.GiteaQuickLinkResolver.Context;
import org.febit.libci.platform.console.util.GiteaErrors;

import lombok.extern.slf4j.Slf4j;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class GiteaBotService {

    private static final String BOT_SCOPE = "read:repository";
    private static final String BOT_TOKEN_NAME = "libci-quick-link";

    private static final long LOCAL_SOURCE_ID = 0L;
    private static final int TOKEN_SCAN_SIZE = 50;
    private static final int TEMP_PASSWORD_LENGTH = 24;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String PW_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%^&*";

    private final GiteaQuickLinkResolver resolver;

    private final GiteaAdminUserApi adminUserApi;
    private final GiteaUserTokenApi userTokenApi;
    private final GiteaRepoApi repoApi;

    private static SecretString randomPassword() {
        var sb = new StringBuilder(TEMP_PASSWORD_LENGTH);
        for (int i = 0; i < TEMP_PASSWORD_LENGTH; i++) {
            sb.append(PW_CHARS.charAt(RANDOM.nextInt(PW_CHARS.length())));
        }
        return SecretString.of(sb.toString());
    }

    private static GiteaRepoSubject repoSubject(String baseUrl, SecretString token, GiteaBotRepoForm form) {
        return GiteaRepoSubject.builder()
                .baseUrl(baseUrl)
                .accessToken(token)
                .owner(form.getOwner())
                .repo(form.getRepo())
                .build();
    }

    public GiteaBotVO issue(Long projectId, GiteaBotInstanceForm form) {
        var instance = resolver.require(form.getGitInstanceId());
        var bot = resolver.requireBot(instance, projectId);
        var tempPassword = randomPassword();

        createOrEnable(instance, bot, tempPassword);
        var pat = issueToken(instance, bot, tempPassword, BOT_TOKEN_NAME);

        var vo = new GiteaBotVO();
        vo.setUsername(bot.botUsername());
        vo.setToken(pat);
        vo.setIssuedAt(Instant.now());
        return vo;
    }

    public void add(Long projectId, SecretString giteaToken, GiteaBotRepoForm form) {
        var instance = resolver.require(form.getGitInstanceId());
        var bot = resolver.requireBot(instance, projectId);
        var subject = repoSubject(instance.apiBaseUrl(), giteaToken, form);
        var collaborator = GiteaCollaboratorForm.builder()
                .permission("read")
                .build();
        var response = repoApi.addCollaborator(
                subject,
                bot.botUsername(),
                collaborator
        );
        GiteaErrors.ofDelegate(response.getStatus()).failedFrom(response, "add read collaborator");
    }

    public void remove(Long projectId, SecretString giteaToken, GiteaBotRepoForm form) {
        var instance = resolver.require(form.getGitInstanceId());
        var bot = resolver.requireBot(instance, projectId);
        var subject = repoSubject(instance.apiBaseUrl(), giteaToken, form);
        var response = repoApi.removeCollaborator(
                subject,
                bot.botUsername()
        );
        // Only a missing collaborator is idempotent success; any other failure must surface so the caller
        // does not delete the local record while the bot can still pull the repo.
        if (!response.isSuccess() && !response.isFailedWithStatus(HttpStatus.NOT_FOUND.value())) {
            GiteaErrors.ofDelegate(response.getStatus()).failedFrom(response, "remove read collaborator");
        }
    }

    public void revoke(Long projectId, Long gitInstanceId) {
        var instance = resolver.require(gitInstanceId);
        var bot = resolver.requireBot(instance, projectId);
        var admin = GiteaBaseSubject.builder()
                .baseUrl(instance.apiBaseUrl())
                .accessToken(bot.adminToken())
                .build();
        var patchForm = GiteaUserPatchForm.builder()
                .sourceId(LOCAL_SOURCE_ID)
                .active(false)
                .prohibitLogin(true)
                .build();
        var response = adminUserApi.patch(admin, bot.botUsername(), patchForm);
        GiteaErrors.GITEA_REQUEST_FAILED.failedFrom(response, "disable bot " + bot.botUsername());
        revokeAllTokens(admin, bot.botUsername());
    }

    private void createOrEnable(Context instance, BotAccess bot, SecretString tempPassword) {
        var admin = GiteaBaseSubject.builder()
                .baseUrl(instance.apiBaseUrl())
                .accessToken(bot.adminToken())
                .build();
        var createForm = GiteaUserCreateForm.builder()
                .username(bot.botUsername())
                .email(bot.botUsername() + bot.emailSuffix())
                .password(tempPassword)
                .mustChangePassword(false)
                .restricted(false)
                .sendNotify(false)
                .build();
        var created = adminUserApi.create(admin, createForm);
        if (created.isSuccess()) {
            return;
        }
        var patchForm = GiteaUserPatchForm.builder()
                .sourceId(LOCAL_SOURCE_ID)
                .password(tempPassword)
                .active(true)
                .prohibitLogin(false)
                .restricted(false)
                .build();
        var patched = adminUserApi.patch(admin, bot.botUsername(), patchForm);
        if (patched.isFailed()) {
            log.error(
                    "[Gitea] Failed to enable bot: bot={} status={} code={} message={}",
                    bot.botUsername(), patched.getStatus(), patched.getCode(), patched.getMessage()
            );
            GiteaErrors.GITEA_REQUEST_FAILED.failedFrom(patched, "create or enable bot " + bot.botUsername());
        }
    }

    private SecretString issueToken(Context instance, BotAccess bot, SecretString tempPassword, String tokenName) {
        var subject = GiteaBaseSubject.builder()
                .baseUrl(instance.apiBaseUrl())
                .basicAuth(bot.botUsername(), tempPassword)
                .build();
        revokePlatformTokens(subject, bot.botUsername());
        var createForm = GiteaUserTokenCreateForm.builder()
                .name(tokenName)
                .scopes(List.of(BOT_SCOPE))
                .build();
        var response = userTokenApi.create(subject, bot.botUsername(), createForm);
        var payload = response.getData();
        var pat = payload == null ? null : payload.token();
        if (pat == null || pat.isBlank()) {
            log.error(
                    "[Gitea] Empty bot token: bot={} status={} code={} message={}",
                    bot.botUsername(), response.getStatus(), response.getCode(), response.getMessage()
            );
            throw GiteaErrors.GITEA_REQUEST_FAILED.exception(
                    "Gitea returned no token for bot {0} (HTTP {1})",
                    bot.botUsername(), response.getStatus()
            );
        }
        return pat;
    }

    private void revokePlatformTokens(GiteaBaseSubject subject, String botUsername) {
        for (var token : listTokens(subject, botUsername, 1)) {
            if (token.id() == null || token.name() == null || !token.name().startsWith(BOT_TOKEN_NAME)) {
                continue;
            }
            var response = userTokenApi.delete(subject, botUsername, Long.toString(token.id()));
            if (response.isFailedWithStatus(HttpStatus.NOT_FOUND.value())) {
                continue;
            }
            GiteaErrors.GITEA_REQUEST_FAILED.failedFrom(response, "revoke stale token " + token.name());
            log.info("[Gitea] Revoked stale token: bot={} token={}", botUsername, token.name());
        }
    }

    private void revokeAllTokens(GiteaBaseSubject subject, String botUsername) {
        try {
            while (true) {
                var rows = listTokens(subject, botUsername, 1);
                if (rows.isEmpty()) {
                    return;
                }
                int revoked = 0;
                for (var token : rows) {
                    if (revokeTokenQuietly(subject, botUsername, token)) {
                        revoked++;
                    }
                }
                if (revoked == 0 || rows.size() < TOKEN_SCAN_SIZE) {
                    return;
                }
            }
        } catch (RuntimeException e) {
            log.warn("[Gitea] Failed to revoke all tokens: bot={}", botUsername, e);
        }
    }

    private boolean revokeTokenQuietly(GiteaBaseSubject subject, String botUsername, GiteaAccessToken token) {
        if (token.id() == null) {
            return false;
        }
        var response = userTokenApi.delete(subject, botUsername, Long.toString(token.id()));
        if (response.isSuccess() || response.isFailedWithStatus(HttpStatus.NOT_FOUND.value())) {
            return true;
        }
        log.warn(
                "[Gitea] Failed to revoke token: bot={} tokenId={} message={}",
                botUsername, token.id(), response.getMessage()
        );
        return false;
    }

    private List<GiteaAccessToken> listTokens(GiteaBaseSubject subject, String botUsername, int page) {
        var response = userTokenApi.list(subject, botUsername, Pagination.of(page, TOKEN_SCAN_SIZE));
        GiteaErrors.GITEA_REQUEST_FAILED.failedFrom(response, "list bot tokens");
        var result = response.getData();
        if (result == null || result.getRows() == null) {
            return List.of();
        }
        return result.getRows();
    }
}
