/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.service;

import org.apache.commons.lang3.StringUtils;
import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.git.GitInstanceOauthCredential;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.config.SiteProps;
import org.febit.libci.platform.console.repository.GitInstanceRepo;
import org.febit.libci.platform.console.service.GitInstanceCache;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Service
@lombok.RequiredArgsConstructor
@Slf4j
public class GiteaQuickLinkResolver {

    private final GitInstanceRepo gitInstanceRepo;
    private final GitInstanceCache cache;
    private final GiteaInstanceCredentialResolver credentials;
    private final SiteProps siteProps;

    public OAuthAccess requireOauth(Context instance) {
        var oauth = requireOauthConfig(instance);
        return new OAuthAccess(oauth.clientId(), siteProps.oauthRedirectUri(instance.po().getKind()));
    }

    private static GitInstanceOauthCredential requireOauthConfig(Context instance) {
        var oauth = instance.po().getOauthCredential();
        Errors.BAD_REQUEST.whenNull(oauth, "oauthCredential is required");
        Errors.BAD_REQUEST.whenFalse(StringUtils.isNotBlank(oauth.clientId()),
                "oauthCredential.clientId is required");
        return oauth;
    }

    public Context require(Long gitInstanceId) {
        var po = gitInstanceRepo.require(gitInstanceId);
        Errors.BAD_REQUEST.whenFalse(
                po.getKind().isGitea(),
                "Git instance {0} is not a Gitea instance", gitInstanceId
        );
        Errors.BAD_REQUEST.whenFalse(
                Boolean.TRUE.equals(po.getQuickLinkEnabled()),
                "Git instance {0} does not enable quick link", gitInstanceId
        );
        return new Context(cache.apiBaseUrl(gitInstanceId), cache.webBaseUrl(gitInstanceId), po);
    }

    public BotAccess requireBot(Context instance, Long projectId) {
        var po = instance.po();
        var config = po.getQuickLinkConfig();
        var bot = config != null ? config.getGiteaBot() : null;
        Errors.BAD_REQUEST.whenNull(bot, "quickLinkConfig.giteaBot is required");
        Errors.BAD_REQUEST.whenFalse(
                StringUtils.isNotBlank(bot.getUsernamePrefix()),
                "quickLinkConfig.giteaBot.usernamePrefix is required"
        );
        Errors.BAD_REQUEST.whenFalse(
                StringUtils.isNotBlank(bot.getEmailSuffix()),
                "quickLinkConfig.giteaBot.emailSuffix is required"
        );
        return new BotAccess(
                bot.getUsernamePrefix() + "project-" + projectId,
                bot.getEmailSuffix(),
                credentials.requireAdminToken(po.getAdminCredential())
        );
    }

    public SecretString requireClientSecret(Context instance) {
        return credentials.requireClientSecret(requireOauthConfig(instance));
    }

    public record Context(String apiBaseUrl, String webBaseUrl, GitInstancePO po) {
    }

    public record BotAccess(String botUsername, String emailSuffix, SecretString adminToken) {
    }

    public record OAuthAccess(String clientId, @Nullable String redirectUri) {
    }
}
