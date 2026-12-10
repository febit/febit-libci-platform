/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git;

import org.jspecify.annotations.Nullable;

@lombok.experimental.UtilityClass
public class GitInstanceQuickLinkReadiness {

    public enum Missing {
        UNSUPPORTED_KIND,
        OAUTH,
        OAUTH_CLIENT_ID,
        OAUTH_CLIENT_SECRET,
        ADMIN,
        BOT,
        BOT_USERNAME_PREFIX,
        BOT_EMAIL_SUFFIX,
    }

    public static @Nullable Missing firstMissing(
            @Nullable GitInstanceKind kind,
            @Nullable GitInstanceAdminCredential admin,
            @Nullable GitInstanceOauthCredential oauth,
            @Nullable GitInstanceQuickLinkConfig config
    ) {
        if (kind == null || (!kind.isGitea() && !kind.isGitlab())) {
            return Missing.UNSUPPORTED_KIND;
        }
        if (oauth == null) {
            return Missing.OAUTH;
        }
        if (isBlank(oauth.clientId())) {
            return Missing.OAUTH_CLIENT_ID;
        }
        if (oauth.clientSecret() == null) {
            return Missing.OAUTH_CLIENT_SECRET;
        }
        // GitLab provisions its own project access token with the delegate token; no instance-level admin or bot.
        if (!kind.isGitea()) {
            return null;
        }
        if (admin == null) {
            return Missing.ADMIN;
        }
        var bot = config == null ? null : config.getGiteaBot();
        if (bot == null) {
            return Missing.BOT;
        }
        if (isBlank(bot.getUsernamePrefix())) {
            return Missing.BOT_USERNAME_PREFIX;
        }
        if (isBlank(bot.getEmailSuffix())) {
            return Missing.BOT_EMAIL_SUFFIX;
        }
        return null;
    }

    public static boolean isReady(
            @Nullable GitInstanceKind kind,
            @Nullable GitInstanceAdminCredential admin,
            @Nullable GitInstanceOauthCredential oauth,
            @Nullable GitInstanceQuickLinkConfig config
    ) {
        return firstMissing(kind, admin, oauth, config) == null;
    }

    private static boolean isBlank(@Nullable String value) {
        return value == null || value.isBlank();
    }
}
