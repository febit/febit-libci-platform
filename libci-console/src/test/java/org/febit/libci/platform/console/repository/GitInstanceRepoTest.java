/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.common.jooq.SearchForm;
import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.git.GitInstanceAdminCredential;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.GitInstanceOauthCredential;
import org.febit.libci.platform.common.domain.git.GitInstanceQuickLinkConfig;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.model.git.*;
import org.febit.libci.platform.console.repository.dao.GitInstanceDao;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitInstanceRepoTest {

    private static final Long INSTANCE_ID = 9101L;
    private static final CryptoKeyRef KEY_ADMIN = new CryptoKeyRef("git-instance", "v1");
    private static final CryptoKeyRef KEY_OAUTH = new CryptoKeyRef("git-instance", "v2");
    private static final CipherBlob ADMIN_BLOB = new CipherBlob("iv1", "ct1");
    private static final CipherBlob SECRET_BLOB = new CipherBlob("iv2", "ct2");
    private static final CipherBlob NEW_ADMIN_BLOB = new CipherBlob("iv3", "ct3");
    private static final CipherBlob NEW_SECRET_BLOB = new CipherBlob("iv4", "ct4");
    private static final CipherPayload ADMIN_PAYLOAD = new CipherPayload(KEY_ADMIN, ADMIN_BLOB);
    private static final CipherPayload SECRET_PAYLOAD = new CipherPayload(KEY_OAUTH, SECRET_BLOB);
    private static final CipherPayload NEW_ADMIN_PAYLOAD = new CipherPayload(KEY_ADMIN, NEW_ADMIN_BLOB);
    private static final CipherPayload NEW_SECRET_PAYLOAD = new CipherPayload(KEY_OAUTH, NEW_SECRET_BLOB);

    @Mock
    private AppAuth auth;
    @Mock
    private GitInstanceDao dao;
    @Mock
    private StoredValueCipher cipher;
    @Mock
    private Audits audits;

    @InjectMocks
    private GitInstanceRepo repo;

    private static GitInstancePO instance() {
        return instance(GitInstanceKind.GITHUB);
    }

    private static GitInstancePO instance(GitInstanceKind kind) {
        var po = new GitInstancePO();
        po.setId(INSTANCE_ID);
        po.setSlug("gh");
        po.setName(kind.isGitea() ? "Gitea" : "GitHub");
        po.setKind(kind);
        po.setEnabled(true);
        return po;
    }

    @Test
    void requireThrowsWhenTheInstanceIsMissing() {
        when(dao.findById(INSTANCE_ID)).thenReturn(null);

        assertThatThrownBy(() -> repo.require(INSTANCE_ID)).isInstanceOf(BusinessException.class);
    }

    @Test
    void requireReturnsTheStoredInstance() {
        var po = instance();
        when(dao.findById(INSTANCE_ID)).thenReturn(po);

        assertThat(repo.require(INSTANCE_ID)).isSameAs(po);
    }

    @Test
    void searchReturnsTheDaoPage() {
        var page = Page.of(1, 20, 1, List.of(instance()));
        when(dao.page(any(Pagination.class), any(SearchForm.class))).thenReturn(page);

        assertThat(repo.search(Pagination.of(1, 20), new GitInstanceFilter())).isSameAs(page);
    }

    @Test
    void searchKeepsTheQuickLinkConfigOnTheRows() {
        when(dao.page(any(Pagination.class), any(SearchForm.class)))
                .thenReturn(Page.of(1, 20, 2, List.of(instance(), instanceWithCompleteConfig())));

        var rows = repo.search(Pagination.of(1, 20), new GitInstanceFilter()).getRows();

        assertNull(rows.get(0).getAdminCredential());
        assertNotNull(rows.get(1).getAdminCredential());
    }

    @Test
    void listReturnsTheDaoRows() {
        var rows = List.of(instance());
        when(dao.listBy(any(SearchForm.class))).thenReturn(rows);

        assertThat(repo.list(new GitInstanceFilter())).isSameAs(rows);
    }

    @Test
    void disablingAnInstanceSkipsTheQuickLinkValidation() {
        var po = instance();
        when(dao.findById(INSTANCE_ID)).thenReturn(po);
        when(dao.updateEnabled(INSTANCE_ID, false, auth)).thenReturn(true);

        repo.disable(INSTANCE_ID);

        verify(audits).publish(any());
        verifyNoInteractions(cipher);
    }

    @Test
    void enablingAnInstanceWithoutAConfigPublishesTheEnabledAudit() {
        when(dao.findById(INSTANCE_ID)).thenReturn(instance());
        when(dao.updateEnabled(INSTANCE_ID, true, auth)).thenReturn(true);

        repo.enable(INSTANCE_ID);

        verify(dao).updateEnabled(eq(INSTANCE_ID), eq(true), any());
        verify(audits).publish(any());
    }

    @Test
    void disableThrowsWhenTheRowDisappearedUnderneath() {
        when(dao.findById(INSTANCE_ID)).thenReturn(instance());
        when(dao.updateEnabled(INSTANCE_ID, false, auth)).thenReturn(false);

        assertThatThrownBy(() -> repo.disable(INSTANCE_ID))
                .isInstanceOf(BusinessException.class);

        verifyNoInteractions(audits);
    }

    @Test
    void createDefaultsTheDescriptionToEmpty() {
        doAnswer(inv -> {
            inv.<GitInstancePO>getArgument(0).setId(INSTANCE_ID);
            return 1;
        }).when(dao).insert(any(GitInstancePO.class));
        var form = createForm();

        var po = repo.create(form);

        assertThat(po.getDescription()).isEmpty();
        assertThat(po.getQuickLinkEnabled()).isFalse();
        assertThat(po.getQuickLinkConfig()).isNotNull();
        verify(audits).publish(any());
        verifyNoInteractions(cipher);
    }

    @Test
    void createRejectsADuplicateSlug() {
        when(dao.existsBySlug("gh")).thenReturn(true);
        var form = createForm();

        assertThatThrownBy(() -> repo.create(form)).isInstanceOf(BusinessException.class);

        verify(dao, never()).insert(any(GitInstancePO.class));
        verifyNoInteractions(audits);
    }

    @Test
    void updateKeepsTheQuickLinkFlagsWhenOmitted() {
        var po = instance();
        po.setQuickLinkEnabled(false);
        when(dao.findById(INSTANCE_ID)).thenReturn(po);
        when(dao.updateBasics(po, auth)).thenReturn(true);
        var form = new GitInstanceUpdateForm();
        form.setName("Renamed");

        repo.update(INSTANCE_ID, form);

        assertThat(po.getName()).isEqualTo("Renamed");
        assertThat(po.getQuickLinkEnabled()).isFalse();
        verify(dao).updateBasics(po, auth);
        verify(dao, never()).update(any(GitInstancePO.class));
        verify(audits).publish(any());
    }

    private static GitInstanceQuickLinkConfig.GiteaBot bot() {
        var bot = new GitInstanceQuickLinkConfig.GiteaBot();
        bot.setUsernamePrefix("libci-bot-");
        bot.setEmailSuffix("@example.com");
        return bot;
    }

    private static GitInstanceOauthInput oauthInput() {
        var oauth = new GitInstanceOauthInput();
        oauth.setClientId("client-id");
        return oauth;
    }

    private static GitInstanceOauthCredential oauth() {
        return new GitInstanceOauthCredential(KEY_OAUTH, "client-id", SECRET_BLOB);
    }

    private static GitInstancePO instanceWithCompleteConfig() {
        var po = instance(GitInstanceKind.GITEA_CE);
        po.setAdminCredential(new GitInstanceAdminCredential(KEY_ADMIN, "admin", ADMIN_BLOB));
        po.setOauthCredential(oauth());
        var config = new GitInstanceQuickLinkConfig();
        config.setGiteaBot(bot());
        po.setQuickLinkConfig(config);
        return po;
    }

    private static GitInstanceAdminInput adminInput(String username, String accessToken) {
        var input = new GitInstanceAdminInput();
        input.setUsername(username);
        input.setAccessToken(SecretString.ofNullable(accessToken));
        return input;
    }

    private static GitInstanceAdminCreateInput createAdminInput(String username, String accessToken) {
        var input = new GitInstanceAdminCreateInput();
        input.setUsername(username);
        input.setAccessToken(SecretString.ofNullable(accessToken));
        return input;
    }

    private static GitInstanceQuickLinkConfigInput configInput() {
        var input = new GitInstanceQuickLinkConfigInput();
        input.setGiteaBot(bot());
        return input;
    }

    private static GitInstanceCreateForm createForm() {
        var form = new GitInstanceCreateForm();
        form.setSlug("gh");
        form.setName("Gitea");
        form.setKind(GitInstanceKind.GITEA_CE);
        form.setEnabled(true);
        return form;
    }

    @Test
    void enablingAnInstanceWithACompleteConfigPublishesTheEnabledAudit() {
        var existing = instanceWithCompleteConfig();
        existing.setQuickLinkEnabled(true);
        when(dao.findById(INSTANCE_ID)).thenReturn(existing);
        when(dao.updateEnabled(INSTANCE_ID, true, auth)).thenReturn(true);

        repo.enable(INSTANCE_ID);

        verify(dao).updateEnabled(eq(INSTANCE_ID), eq(true), any());
        verify(audits).publish(any());
        verifyNoInteractions(cipher);
    }

    @Test
    void createEncryptsBothQuickLinkSecrets() throws CryptoException {
        doAnswer(inv -> {
            inv.<GitInstancePO>getArgument(0).setId(INSTANCE_ID);
            return 1;
        }).when(dao).insert(any(GitInstancePO.class));
        when(cipher.encryptUtf8("admin-token", "git-instance")).thenReturn(ADMIN_PAYLOAD);
        when(cipher.encryptUtf8("client-secret", "git-instance")).thenReturn(SECRET_PAYLOAD);
        var admin = createAdminInput("admin", "admin-token");
        var oauth = oauthInput();
        oauth.setClientSecret(SecretString.of("client-secret"));
        var form = createForm();
        form.setQuickLinkEnabled(true);
        form.setAdminCredential(admin);
        form.setOauthCredential(oauth);
        form.setQuickLinkConfig(configInput());

        var po = repo.create(form);

        assertThat(po.getAdminCredential().accessToken()).isEqualTo(ADMIN_BLOB);
        assertThat(po.getAdminCredential().username()).isEqualTo("admin");
        assertThat(po.getAdminCredential().keyRef()).isEqualTo(KEY_ADMIN);
        assertThat(po.getOauthCredential().clientSecret()).isEqualTo(SECRET_BLOB);
        assertThat(po.getOauthCredential().keyRef()).isEqualTo(KEY_OAUTH);
    }

    @Test
    void createRejectsQuickLinkWithoutAConfig() {
        var form = createForm();
        form.setQuickLinkEnabled(true);

        assertThatThrownBy(() -> repo.create(form)).isInstanceOf(BusinessException.class);

        verify(dao, never()).insert(any(GitInstancePO.class));
    }

    @Test
    void updateKeepsTheStoredSecretsWhenTheInputOmitsThem() {
        var existing = instanceWithCompleteConfig();
        existing.setQuickLinkEnabled(true);
        when(dao.findById(INSTANCE_ID)).thenReturn(existing);
        when(dao.updateAdminCredential(eq(INSTANCE_ID), any(), any())).thenReturn(true);
        when(dao.updateOauthCredential(eq(INSTANCE_ID), any(), any())).thenReturn(true);

        repo.setAdminCredential(INSTANCE_ID, adminInput(null, null));

        verify(dao).updateAdminCredential(INSTANCE_ID,
                new GitInstanceAdminCredential(KEY_ADMIN, "admin", ADMIN_BLOB), auth);
        verify(dao, never()).updateOauthCredential(any(), any(), any());

        clearInvocations(dao);

        repo.setOauthCredential(INSTANCE_ID, oauthInput());

        verify(dao).updateOauthCredential(INSTANCE_ID,
                new GitInstanceOauthCredential(KEY_OAUTH, "client-id", SECRET_BLOB), auth);
        verify(dao, never()).updateAdminCredential(any(), any(), any());
        verifyNoInteractions(cipher);
    }

    @Test
    void setAdminCredentialFailsWhenRowDisappears() throws CryptoException {
        when(dao.findById(INSTANCE_ID)).thenReturn(instanceWithCompleteConfig());
        when(cipher.encryptUtf8("token", "git-instance")).thenReturn(ADMIN_PAYLOAD);
        when(dao.updateAdminCredential(eq(INSTANCE_ID), any(), any())).thenReturn(false);

        assertThatThrownBy(() -> repo.setAdminCredential(INSTANCE_ID, adminInput("admin", "token")))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void updatingOneSecretKeepsTheOtherSecretsKeyRefAndBlob() throws CryptoException {
        var existing = instanceWithCompleteConfig();
        existing.setQuickLinkEnabled(true);
        when(dao.findById(INSTANCE_ID)).thenReturn(existing);
        when(dao.updateAdminCredential(eq(INSTANCE_ID), any(), any())).thenReturn(true);
        when(dao.updateOauthCredential(eq(INSTANCE_ID), any(), any())).thenReturn(true);
        when(cipher.encryptUtf8("new-admin-token", "git-instance")).thenReturn(NEW_ADMIN_PAYLOAD);
        when(cipher.encryptUtf8("new-client-secret", "git-instance")).thenReturn(NEW_SECRET_PAYLOAD);

        repo.setAdminCredential(INSTANCE_ID, adminInput("new-admin", "new-admin-token"));

        verify(dao).updateAdminCredential(INSTANCE_ID,
                new GitInstanceAdminCredential(KEY_ADMIN, "new-admin", NEW_ADMIN_BLOB), auth);
        verify(dao, never()).updateOauthCredential(any(), any(), any());

        clearInvocations(dao);

        var oauthWithSecret = oauthInput();
        oauthWithSecret.setClientSecret(SecretString.of("new-client-secret"));
        repo.setOauthCredential(INSTANCE_ID, oauthWithSecret);

        verify(dao).updateOauthCredential(INSTANCE_ID,
                new GitInstanceOauthCredential(KEY_OAUTH, "client-id", NEW_SECRET_BLOB), auth);
        verify(dao, never()).updateAdminCredential(any(), any(), any());
    }

    @Test
    void enableQuickLinkRequiresCompleteConfig() {
        var missingOauth = instanceWithCompleteConfig();
        missingOauth.setOauthCredential(null);
        var missingClientId = instanceWithCompleteConfig();
        missingClientId.setOauthCredential(new GitInstanceOauthCredential(KEY_OAUTH, "", SECRET_BLOB));
        var missingClientSecret = instanceWithCompleteConfig();
        missingClientSecret.setOauthCredential(new GitInstanceOauthCredential(KEY_OAUTH, "client-id", null));
        var missingAdmin = instanceWithCompleteConfig();
        missingAdmin.setAdminCredential(null);
        var missingConfig = instanceWithCompleteConfig();
        missingConfig.setQuickLinkConfig(null);
        var missingBot = instanceWithCompleteConfig();
        missingBot.setQuickLinkConfig(new GitInstanceQuickLinkConfig());
        var missingUsernamePrefix = instanceWithCompleteConfig();
        missingUsernamePrefix.getQuickLinkConfig().getGiteaBot().setUsernamePrefix(null);
        var missingEmailSuffix = instanceWithCompleteConfig();
        missingEmailSuffix.getQuickLinkConfig().getGiteaBot().setEmailSuffix(null);

        for (var po : List.of(missingOauth, missingClientId, missingClientSecret,
                missingAdmin, missingConfig, missingBot, missingUsernamePrefix, missingEmailSuffix)) {
            when(dao.findById(INSTANCE_ID)).thenReturn(po);
            assertThatThrownBy(() -> repo.enableQuickLink(INSTANCE_ID))
                    .isInstanceOf(BusinessException.class);
        }
        verify(dao, never()).updateQuickLinkEnabled(any(), any(Boolean.class), any());
        verifyNoInteractions(audits);

        var complete = instanceWithCompleteConfig();
        when(dao.findById(INSTANCE_ID)).thenReturn(complete);
        when(dao.updateQuickLinkEnabled(INSTANCE_ID, true, auth)).thenReturn(true);

        repo.enableQuickLink(INSTANCE_ID);

        verify(dao).updateQuickLinkEnabled(INSTANCE_ID, true, auth);
        verify(audits).publish(any());
    }

    @Test
    void clearCredentialRejectedWhenQuickLinkEnabled() {
        var po = instanceWithCompleteConfig();
        po.setQuickLinkEnabled(true);
        when(dao.findById(INSTANCE_ID)).thenReturn(po);

        assertThatThrownBy(() -> repo.clearAdminCredential(INSTANCE_ID))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> repo.clearOauthCredential(INSTANCE_ID))
                .isInstanceOf(BusinessException.class);

        verify(dao, never()).updateAdminCredential(any(), any(), any());
        verify(dao, never()).updateOauthCredential(any(), any(), any());
    }

    @Test
    void setQuickLinkConfigUpdatesOnlyTheConfigColumn() {
        var existing = instanceWithCompleteConfig();
        when(dao.findById(INSTANCE_ID)).thenReturn(existing);
        when(dao.updateQuickLinkConfig(eq(INSTANCE_ID), any(), any())).thenReturn(true);

        repo.setQuickLinkConfig(INSTANCE_ID, configInput());

        verify(dao).updateQuickLinkConfig(INSTANCE_ID, existing.getQuickLinkConfig(), auth);
        verify(dao, never()).updateAdminCredential(any(), any(), any());
        verify(dao, never()).updateOauthCredential(any(), any(), any());
    }

    @Test
    void setQuickLinkConfigRejectsChangingImmutableBotFields() {
        when(dao.findById(INSTANCE_ID)).thenReturn(instanceWithCompleteConfig());

        var changedPrefix = configInput();
        changedPrefix.getGiteaBot().setUsernamePrefix("other-bot-");
        assertThatThrownBy(() -> repo.setQuickLinkConfig(INSTANCE_ID, changedPrefix))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("usernamePrefix");

        var changedSuffix = configInput();
        changedSuffix.getGiteaBot().setEmailSuffix("@other.example");
        assertThatThrownBy(() -> repo.setQuickLinkConfig(INSTANCE_ID, changedSuffix))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("emailSuffix");

        verify(dao, never()).updateQuickLinkConfig(any(), any(), any());
    }

    @Test
    void setQuickLinkConfigFillsPreviouslyBlankBotFields() {
        var existing = instance(GitInstanceKind.GITEA_CE);
        when(dao.findById(INSTANCE_ID)).thenReturn(existing);
        when(dao.updateQuickLinkConfig(eq(INSTANCE_ID), any(), any())).thenReturn(true);

        repo.setQuickLinkConfig(INSTANCE_ID, configInput());

        verify(dao).updateQuickLinkConfig(INSTANCE_ID, existing.getQuickLinkConfig(), auth);
    }

    @Test
    void updatingAConfigWhileEnabledRejectsAnIncompleteResult() {
        var missingAdmin = instanceWithCompleteConfig();
        missingAdmin.setQuickLinkEnabled(true);
        missingAdmin.setAdminCredential(null);
        when(dao.findById(INSTANCE_ID)).thenReturn(missingAdmin);
        assertThatThrownBy(() -> repo.setQuickLinkConfig(INSTANCE_ID, configInput()))
                .isInstanceOf(BusinessException.class);

        var missingOauth = instanceWithCompleteConfig();
        missingOauth.setQuickLinkEnabled(true);
        missingOauth.setOauthCredential(null);
        when(dao.findById(INSTANCE_ID)).thenReturn(missingOauth);
        assertThatThrownBy(() -> repo.setQuickLinkConfig(INSTANCE_ID, configInput()))
                .isInstanceOf(BusinessException.class);

        verify(dao, never()).updateQuickLinkConfig(any(), any(), any());
    }

    @Test
    void blankInputsKeepTheStoredCredentials() throws CryptoException {
        var existing = instanceWithCompleteConfig();
        existing.setQuickLinkEnabled(true);
        when(dao.findById(INSTANCE_ID)).thenReturn(existing);
        when(dao.updateAdminCredential(eq(INSTANCE_ID), any(), any())).thenReturn(true);
        when(dao.updateOauthCredential(eq(INSTANCE_ID), any(), any())).thenReturn(true);

        repo.setAdminCredential(INSTANCE_ID, adminInput(" ", " "));
        repo.setOauthCredential(INSTANCE_ID, new GitInstanceOauthInput());

        verify(dao).updateAdminCredential(INSTANCE_ID,
                new GitInstanceAdminCredential(KEY_ADMIN, "admin", ADMIN_BLOB), auth);
        verify(dao).updateOauthCredential(INSTANCE_ID, oauth(), auth);
        verifyNoInteractions(cipher);
    }
}
