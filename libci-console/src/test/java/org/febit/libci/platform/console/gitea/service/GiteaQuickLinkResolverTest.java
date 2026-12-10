/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.crypto.WithCryptoKeyRef;
import org.febit.libci.platform.common.domain.git.GitInstanceAdminCredential;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.GitInstanceOauthCredential;
import org.febit.libci.platform.common.domain.git.GitInstanceQuickLinkConfig;
import org.febit.libci.platform.console.config.SiteProps;
import org.febit.libci.platform.console.repository.GitInstanceRepo;
import org.febit.libci.platform.console.service.GitInstanceCache;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GiteaQuickLinkResolverTest {

    private static final Long INSTANCE_ID = 9101L;
    private static final CryptoKeyRef ADMIN_KEY_REF = new CryptoKeyRef("git-instance-admin", "v1");
    private static final CryptoKeyRef OAUTH_KEY_REF = new CryptoKeyRef("git-instance-oauth", "v1");
    private static final CipherBlob TOKEN_BLOB = new CipherBlob("iv", "ct");
    private static final String REDIRECT_URI = "https://console/-/oauth/gitea/callback";

    @Mock
    private GitInstanceRepo gitInstanceRepo;
    @Mock
    private GitInstanceCache cache;
    @Mock
    private StoredValueCipher cipher;
    @Mock
    private SiteProps siteProps;

    private GiteaQuickLinkResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new GiteaQuickLinkResolver(
                gitInstanceRepo, cache, new GiteaInstanceCredentialResolver(cipher), siteProps);
        lenient().when(siteProps.oauthRedirectUri(GitInstanceKind.GITEA_CE)).thenReturn(REDIRECT_URI);
    }

    private static GitInstanceOauthCredential oauth(String clientId) {
        return new GitInstanceOauthCredential(OAUTH_KEY_REF, clientId, TOKEN_BLOB);
    }

    private static GitInstanceAdminCredential admin() {
        return new GitInstanceAdminCredential(ADMIN_KEY_REF, "admin-user", TOKEN_BLOB);
    }

    private static GitInstanceQuickLinkConfig.GiteaBot bot(String prefix, String suffix) {
        var bot = new GitInstanceQuickLinkConfig.GiteaBot();
        bot.setUsernamePrefix(prefix);
        bot.setEmailSuffix(suffix);
        return bot;
    }

    private static GitInstanceQuickLinkConfig config() {
        var config = new GitInstanceQuickLinkConfig();
        config.setGiteaBot(bot("libci-bot-", "@example.com"));
        return config;
    }

    private static GitInstancePO po() {
        var po = new GitInstancePO();
        po.setId(INSTANCE_ID);
        po.setKind(GitInstanceKind.GITEA_CE);
        po.setQuickLinkEnabled(true);
        po.setAdminCredential(admin());
        po.setOauthCredential(oauth("client-1"));
        po.setQuickLinkConfig(config());
        return po;
    }

    private static GiteaQuickLinkResolver.Context context(GitInstancePO po) {
        return new GiteaQuickLinkResolver.Context("https://gitea.example.com", "https://gitea.example.com", po);
    }

    @Test
    void requireOauth_exposesClientIdAndRedirect() {
        var access = resolver.requireOauth(context(po()));

        assertEquals("client-1", access.clientId());
        assertEquals(REDIRECT_URI, access.redirectUri());
    }

    @Test
    void requireOauth_rejectsMissingOauthConfig() {
        var po = po();
        po.setOauthCredential(null);

        var ex = assertThrows(RuntimeException.class,
                () -> resolver.requireOauth(context(po)));

        assertThat(ex).hasMessageContaining("oauthCredential is required");
    }

    @Test
    void requireOauth_rejectsBlankClientId() {
        var po = po();
        po.setOauthCredential(oauth("  "));

        var ex = assertThrows(RuntimeException.class,
                () -> resolver.requireOauth(context(po)));

        assertThat(ex).hasMessageContaining("clientId is required");
    }

    @Test
    void require_buildsContextWithInstanceBaseUrl() {
        when(gitInstanceRepo.require(INSTANCE_ID)).thenReturn(po());
        when(cache.apiBaseUrl(INSTANCE_ID)).thenReturn("https://gitea.example.com");
        when(cache.webBaseUrl(INSTANCE_ID)).thenReturn("https://gitea.example.com");

        var context = resolver.require(INSTANCE_ID);

        assertEquals("https://gitea.example.com", context.apiBaseUrl());
        assertEquals("https://gitea.example.com", context.webBaseUrl());
        assertEquals(OAUTH_KEY_REF, context.po().getOauthCredential().keyRef());
        assertNotNull(context.po());
    }

    @Test
    void require_rejectsNonGiteaInstance() {
        var po = po();
        po.setKind(GitInstanceKind.GITHUB);
        when(gitInstanceRepo.require(INSTANCE_ID)).thenReturn(po);

        var ex = assertThrows(RuntimeException.class, () -> resolver.require(INSTANCE_ID));

        assertThat(ex).hasMessageContaining("is not a Gitea instance");
    }

    @Test
    void require_rejectsInstanceWithoutQuickLinkEnabled() {
        var po = po();
        po.setQuickLinkEnabled(false);
        when(gitInstanceRepo.require(INSTANCE_ID)).thenReturn(po);

        var ex = assertThrows(RuntimeException.class, () -> resolver.require(INSTANCE_ID));

        assertThat(ex).hasMessageContaining("does not enable quick link");
    }

    @Test
    void require_rejectsInstanceWithoutConfig() {
        var po = po();
        po.setQuickLinkConfig(null);
        when(gitInstanceRepo.require(INSTANCE_ID)).thenReturn(po);
        when(cache.apiBaseUrl(INSTANCE_ID)).thenReturn("https://gitea.example.com");
        when(cache.webBaseUrl(INSTANCE_ID)).thenReturn("https://gitea.example.com");

        var context = resolver.require(INSTANCE_ID);
        var ex = assertThrows(RuntimeException.class, () -> resolver.requireBot(context, 42L));

        assertThat(ex).hasMessageContaining("quickLinkConfig.giteaBot is required");
    }

    @Test
    void require_rejectsInstanceWithoutEncryptionKey() throws CryptoException {
        var po = po();
        po.setOauthCredential(new GitInstanceOauthCredential(null, "client-1", TOKEN_BLOB));
        when(cipher.decryptUtf8(any(), any())).thenThrow(new RuntimeException("has no encryption key"));

        var ex = assertThrows(RuntimeException.class,
                () -> resolver.requireClientSecret(context(po)));

        assertThat(ex).hasMessageContaining("has no encryption key");
    }

    @Test
    void requireBot_derivesBotIdentityAndDecryptsAdminToken() throws CryptoException {
        when(cipher.decryptUtf8(any(), any())).thenReturn("admin-token");

        var access = resolver.requireBot(context(po()), 42L);

        assertEquals("libci-bot-project-42", access.botUsername());
        assertEquals("@example.com", access.emailSuffix());
        assertEquals("admin-token", access.adminToken().reveal());
        var holder = ArgumentCaptor.forClass(WithCryptoKeyRef.class);
        var blobCaptor = ArgumentCaptor.forClass(CipherBlob.class);
        verify(cipher).decryptUtf8(holder.capture(), blobCaptor.capture());
        assertThat(holder.getValue()).isInstanceOf(GitInstanceAdminCredential.class);
        assertEquals(ADMIN_KEY_REF, holder.getValue().keyRef());
        assertEquals(TOKEN_BLOB, blobCaptor.getValue());
    }

    @TableTest("""
            Scenario                 | projectId | expectBotUsername
            project 42 derives name  | 42        | libci-bot-project-42
            project 108 derives name | 108       | libci-bot-project-108
            """)
    void botUsernameIsDerivedFromProjectId(long projectId, String expectBotUsername) throws CryptoException {
        when(cipher.decryptUtf8(any(), any())).thenReturn("admin-token");
        var access = resolver.requireBot(context(po()), projectId);

        assertThat(access.botUsername()).as("projectId=%s", projectId).isEqualTo(expectBotUsername);
    }

    @Test
    void requireBot_rejectsMissingBotConfig() {
        var po = po();
        po.setQuickLinkConfig(new GitInstanceQuickLinkConfig());

        var ex = assertThrows(RuntimeException.class, () -> resolver.requireBot(context(po), 42L));

        assertThat(ex).hasMessageContaining("quickLinkConfig.giteaBot is required");
    }

    @Test
    void requireBot_rejectsIncompleteBotConfig() {
        var config = new GitInstanceQuickLinkConfig();
        config.setGiteaBot(bot("", "@example.com"));
        var po = po();
        po.setQuickLinkConfig(config);

        var ex = assertThrows(RuntimeException.class, () -> resolver.requireBot(context(po), 42L));

        assertThat(ex).hasMessageContaining("usernamePrefix is required");
    }

    @Test
    void requireClientSecret_decryptsOauthSecret() throws CryptoException {
        when(cipher.decryptUtf8(any(), any())).thenReturn("client-secret");

        assertEquals("client-secret", resolver.requireClientSecret(context(po())).reveal());
        var holder = ArgumentCaptor.forClass(WithCryptoKeyRef.class);
        var blobCaptor = ArgumentCaptor.forClass(CipherBlob.class);
        verify(cipher).decryptUtf8(holder.capture(), blobCaptor.capture());
        assertThat(holder.getValue()).isInstanceOf(GitInstanceOauthCredential.class);
        assertEquals(OAUTH_KEY_REF, holder.getValue().keyRef());
        assertEquals(TOKEN_BLOB, blobCaptor.getValue());
    }

    @Test
    void requireDecrypted_wrapsCryptoFailure() throws CryptoException {
        when(cipher.decryptUtf8(any(), any()))
                .thenThrow(new CryptoException("bad key"));

        var ex = assertThrows(IllegalStateException.class,
                () -> resolver.requireClientSecret(context(po())));

        assertThat(ex).hasMessageContaining("oauth client secret");
    }
}
