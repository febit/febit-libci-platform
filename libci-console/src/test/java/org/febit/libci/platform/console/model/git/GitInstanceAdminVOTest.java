/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.git.GitInstanceAdminCredential;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.GitInstanceOauthCredential;
import org.febit.libci.platform.common.domain.git.GitInstanceQuickLinkConfig;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GitInstanceAdminVOTest {

    private static final CryptoKeyRef KEY = new CryptoKeyRef("git-instance", "v1");
    private static final CipherBlob BLOB = new CipherBlob("iv", "ct");

    private static String redirectUri(GitInstanceKind kind) {
        if (kind.isGitlab()) {
            return "https://console/-/oauth/gitlab/callback";
        }
        return kind.isGitea() ? "https://console/-/oauth/gitea/callback" : null;
    }

    private static GitInstancePO po(GitInstanceKind kind) {
        var po = new GitInstancePO();
        po.setId(7L);
        po.setSlug("instance-1");
        po.setName("Instance");
        po.setEnabled(true);
        po.setKind(kind);
        po.setQuickLinkEnabled(true);
        po.setAdminCredential(new GitInstanceAdminCredential(KEY, "admin", BLOB));
        po.setOauthCredential(new GitInstanceOauthCredential(KEY, "client-id", BLOB));
        var bot = new GitInstanceQuickLinkConfig.GiteaBot();
        bot.setUsernamePrefix("libci-bot-");
        bot.setEmailSuffix("@example.com");
        var config = new GitInstanceQuickLinkConfig();
        config.setGiteaBot(bot);
        po.setQuickLinkConfig(config);
        return po;
    }

    @Test
    void giteaProjectsAdminAndQuickLinkConfig() {
        var kind = GitInstanceKind.GITEA_CE;
        var vo = GitInstanceAdminVO.of(po(kind), redirectUri(kind));

        assertNotNull(vo.getAdminCredential());
        assertEquals("admin", vo.getAdminCredential().username());
        assertEquals("https://console/-/oauth/gitea/callback", vo.getOauthCredential().redirectUri());
        assertTrue(vo.getAdminCredential().accessTokenConfigured());
        assertNotNull(vo.getQuickLinkConfig());
        assertEquals("libci-bot-", vo.getQuickLinkConfig().giteaBot().getUsernamePrefix());
        assertTrue(vo.isQuickLinkReady());
    }

    @Test
    void giteaProjectsEmptyConfigWhenCredentialsMissing() {
        var kind = GitInstanceKind.GITEA_CE;
        var po = po(kind);
        po.setAdminCredential(null);
        po.setQuickLinkConfig(null);

        var vo = GitInstanceAdminVO.of(po, redirectUri(kind));

        assertNotNull(vo.getAdminCredential());
        assertNull(vo.getAdminCredential().username());
        assertFalse(vo.getAdminCredential().accessTokenConfigured());
        assertNotNull(vo.getQuickLinkConfig());
        assertNull(vo.getQuickLinkConfig().giteaBot());
        assertFalse(vo.isQuickLinkReady());
    }

    @Test
    void gitlabHidesAdminAndQuickLinkConfig() {
        var kind = GitInstanceKind.GITLAB_CE;
        var vo = GitInstanceAdminVO.of(po(kind), redirectUri(kind));

        assertNull(vo.getAdminCredential());
        assertNull(vo.getQuickLinkConfig());
        assertEquals("client-id", vo.getOauthCredential().clientId());
        assertEquals("https://console/-/oauth/gitlab/callback", vo.getOauthCredential().redirectUri());
        assertTrue(vo.isQuickLinkReady());
    }

    @Test
    void githubHidesAdminAndQuickLinkConfig() {
        var kind = GitInstanceKind.GITHUB;
        var vo = GitInstanceAdminVO.of(po(kind), redirectUri(kind));

        assertNull(vo.getAdminCredential());
        assertNull(vo.getQuickLinkConfig());
        assertNotNull(vo.getOauthCredential());
        assertNull(vo.getOauthCredential().redirectUri());
        assertFalse(vo.isQuickLinkReady());
    }
}
