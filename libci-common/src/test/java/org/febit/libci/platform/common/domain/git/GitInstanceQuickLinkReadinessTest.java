/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GitInstanceQuickLinkReadinessTest {

    private static final CryptoKeyRef KEY = new CryptoKeyRef("git-instance", "v1");
    private static final CipherBlob BLOB = new CipherBlob("iv", "ct");

    private record Fixtures(
            GitInstanceAdminCredential admin,
            GitInstanceOauthCredential oauth,
            GitInstanceQuickLinkConfig config
    ) {
        static Fixtures complete() {
            return new Fixtures(
                    new GitInstanceAdminCredential(KEY, "admin", BLOB),
                    new GitInstanceOauthCredential(KEY, "client-id", BLOB),
                    GitInstanceQuickLinkReadinessTest.config("libci-bot-", "@example.com")
            );
        }
    }

    private static GitInstanceQuickLinkConfig config(String usernamePrefix, String emailSuffix) {
        var bot = new GitInstanceQuickLinkConfig.GiteaBot();
        bot.setUsernamePrefix(usernamePrefix);
        bot.setEmailSuffix(emailSuffix);
        var config = new GitInstanceQuickLinkConfig();
        config.setGiteaBot(bot);
        return config;
    }

    @Test
    void giteaCompleteConfigurationIsReady() {
        var fixtures = Fixtures.complete();

        assertNull(GitInstanceQuickLinkReadiness.firstMissing(
                GitInstanceKind.GITEA_CE, fixtures.admin, fixtures.oauth, fixtures.config
        ));
        assertTrue(GitInstanceQuickLinkReadiness.isReady(
                GitInstanceKind.GITEA_CE, fixtures.admin, fixtures.oauth, fixtures.config
        ));
    }

    @Test
    void gitlabNeedsOnlyOauth() {
        var fixtures = Fixtures.complete();

        assertNull(GitInstanceQuickLinkReadiness.firstMissing(
                GitInstanceKind.GITLAB_CE, null, fixtures.oauth, null
        ));
        assertTrue(GitInstanceQuickLinkReadiness.isReady(
                GitInstanceKind.GITLAB_CE, null, fixtures.oauth, null
        ));
    }

    @Test
    void gitlabStillRequiresOauth() {
        var fixtures = Fixtures.complete();

        assertEquals(
                GitInstanceQuickLinkReadiness.Missing.OAUTH,
                GitInstanceQuickLinkReadiness.firstMissing(GitInstanceKind.GITLAB_ULTIMATE, null, null, null)
        );
        assertFalse(GitInstanceQuickLinkReadiness.isReady(GitInstanceKind.GITLAB_PREMIUM, null, null, null));
    }

    @Test
    void unsupportedKindsAreRejectedBeforeCredentialChecks() {
        var fixtures = Fixtures.complete();

        for (var kind : new GitInstanceKind[] {GitInstanceKind.GITHUB, GitInstanceKind.OTHERS, null}) {
            assertEquals(
                    GitInstanceQuickLinkReadiness.Missing.UNSUPPORTED_KIND,
                    GitInstanceQuickLinkReadiness.firstMissing(kind, fixtures.admin, fixtures.oauth, fixtures.config)
            );
        }
    }

    @Test
    void reportsTheFirstMissingPartForGitea() {
        var fixtures = Fixtures.complete();
        var oauthWithoutSecret = new GitInstanceOauthCredential(KEY, "client-id", null);
        var kind = GitInstanceKind.GITEA_CE;

        assertEquals(
                GitInstanceQuickLinkReadiness.Missing.OAUTH_CLIENT_ID,
                GitInstanceQuickLinkReadiness.firstMissing(
                        kind,
                        fixtures.admin,
                        new GitInstanceOauthCredential(KEY, " ", BLOB),
                        fixtures.config
                )
        );
        assertEquals(
                GitInstanceQuickLinkReadiness.Missing.OAUTH_CLIENT_SECRET,
                GitInstanceQuickLinkReadiness.firstMissing(kind, fixtures.admin, oauthWithoutSecret, fixtures.config)
        );
        assertEquals(
                GitInstanceQuickLinkReadiness.Missing.ADMIN,
                GitInstanceQuickLinkReadiness.firstMissing(kind, null, fixtures.oauth, fixtures.config)
        );
        assertEquals(
                GitInstanceQuickLinkReadiness.Missing.BOT,
                GitInstanceQuickLinkReadiness.firstMissing(kind, fixtures.admin, fixtures.oauth, null)
        );
        assertEquals(
                GitInstanceQuickLinkReadiness.Missing.BOT_USERNAME_PREFIX,
                GitInstanceQuickLinkReadiness.firstMissing(
                        kind, fixtures.admin, fixtures.oauth, config(" ", "@example.com")
                )
        );
        assertEquals(
                GitInstanceQuickLinkReadiness.Missing.BOT_EMAIL_SUFFIX,
                GitInstanceQuickLinkReadiness.firstMissing(
                        kind, fixtures.admin, fixtures.oauth, config("libci-bot-", null)
                )
        );
    }
}
