/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.util.Urls;
import org.febit.libci.platform.common.webhook.WebhookPaths;

import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;

@Validated
@ConfigurationProperties(prefix = "app.site", ignoreUnknownFields = false)
public record SiteProps(
        @NotBlank
        String apiBaseUrl,

        @NotBlank
        String uiBaseUrl,

        @NotBlank
        String integrationBaseUrl
) {

    public SiteProps {
        // Blank values are covered by @NotBlank; anything else must parse as an absolute URL.
        if (apiBaseUrl != null) {
            apiBaseUrl = trimTrailingSlashes(Urls.requireAbsolute(apiBaseUrl, "app.site.api-base-url"));
        }
        if (uiBaseUrl != null) {
            uiBaseUrl = trimTrailingSlashes(Urls.requireAbsolute(uiBaseUrl, "app.site.ui-base-url"));
        }
        if (integrationBaseUrl != null) {
            integrationBaseUrl = trimTrailingSlashes(Urls.requireAbsolute(integrationBaseUrl, "app.site.integration-base-url"));
        }
    }

    public String webhookUrl() {
        return integrationBaseUrl() + WebhookPaths.GITEA;
    }

    public String gitlabWebhookUrl() {
        return integrationBaseUrl() + WebhookPaths.GITLAB;
    }

    @Nullable
    public String oauthRedirectUri(GitInstanceKind kind) {
        return switch (kind) {
            case GITEA_CE, GITEA_CLOUD, GITEA_ENTERPRISE -> uiBaseUrl() + "/-/oauth/gitea/callback";
            case GITLAB_CE, GITLAB_PREMIUM, GITLAB_ULTIMATE -> uiBaseUrl() + "/-/oauth/gitlab/callback";
            case GITHUB, OTHERS -> null;
        };
    }

    private static String trimTrailingSlashes(String url) {
        return url.replaceAll("/+$", "");
    }
}
