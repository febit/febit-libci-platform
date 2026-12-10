/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.apache.commons.lang3.StringUtils;
import org.febit.boot.util.Errors;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.domain.git.GitInstanceAdminCredential;
import org.febit.libci.platform.common.domain.git.GitInstanceBaseUrls;
import org.febit.libci.platform.common.domain.git.GitInstanceOauthCredential;
import org.febit.libci.platform.common.domain.git.GitInstanceQuickLinkConfig;
import org.febit.libci.platform.common.domain.git.GitInstanceQuickLinkReadiness;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.console.model.audit.data.GitInstanceCreatedData;
import org.febit.libci.platform.console.model.audit.data.GitInstanceDisabledData;
import org.febit.libci.platform.console.model.audit.data.GitInstanceEnabledData;
import org.febit.libci.platform.console.model.audit.data.GitInstanceUpdatedData;
import org.febit.libci.platform.console.model.git.*;
import org.febit.libci.platform.console.repository.dao.GitInstanceDao;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static org.febit.lang.util.Defaults.nvl;

@Slf4j
@Repository
@lombok.RequiredArgsConstructor
public class GitInstanceRepo {

    private static final String CIPHER_KEY_ID = "git-instance";
    private final AppAuth auth;
    private final GitInstanceDao dao;
    private final StoredValueCipher cipher;
    private final Audits audits;

    public GitInstancePO require(Long id) {
        var po = dao.findById(id);
        return require(po, id);
    }

    private GitInstancePO require(@Nullable GitInstancePO po, Object id) {
        Errors.NOT_FOUND.whenNull(po, "Git-instance not found: {0}", id);
        assert po != null;
        return po;
    }

    public Page<GitInstancePO> search(Pagination page, GitInstanceFilter form) {
        return dao.page(page, form);
    }

    public Page<GitInstancePO> search(Pagination page, GitInstanceAdminFilter form) {
        return dao.page(page, form);
    }

    public List<GitInstancePO> list(GitInstanceFilter form) {
        return dao.listBy(form);
    }

    public long countBy(GitInstanceFilter form) {
        return dao.countBy(form);
    }

    @Transactional(rollbackFor = Exception.class)
    public void enable(Long id) {
        patchEnabled(id, true);
    }

    @Transactional(rollbackFor = Exception.class)
    public void disable(Long id) {
        patchEnabled(id, false);
    }

    private void patchEnabled(Long id, boolean enabled) {
        var po = require(id);
        var updated = dao.updateEnabled(id, enabled, auth);
        Errors.NOT_FOUND.whenFalse(updated, "Git-instance not found: {0}", id);
        if (enabled) {
            audits.publish(GitInstanceEnabledData.builder()
                    .name(po.getName())
                    .toEvent(ObjectRef.of(po))
            );
        } else {
            audits.publish(GitInstanceDisabledData.builder()
                    .name(po.getName())
                    .toEvent(ObjectRef.of(po))
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public GitInstancePO create(GitInstanceCreateForm form) {
        ConsoleErrors.CONSOLE_NAME_CONFLICT.whenFalse(
                !dao.existsBySlug(form.getSlug()),
                "Git-instance slug conflict: {0}", form.getSlug()
        );
        var po = new GitInstancePO();

        po.setSlug(form.getSlug());
        po.setEnabled(form.getEnabled());
        po.setName(form.getName());
        po.setKind(form.getKind());
        po.setBaseUrls(nvl(form.getBaseUrls(), GitInstanceBaseUrls.empty()));
        po.setCmdbUid(form.getCmdbUid());
        po.setDescription(nvl(form.getDescription(), ""));

        po.setQuickLinkEnabled(Boolean.TRUE.equals(form.getQuickLinkEnabled()));
        applyQuickLinkConfig(po, form.getAdminCredential(), form.getOauthCredential(), form.getQuickLinkConfig());
        if (po.getKind().isGitea()) {
            po.setQuickLinkConfig(nvl(po.getQuickLinkConfig(), new GitInstanceQuickLinkConfig()));
        }
        requireCompleteIfEnabled(po);

        po.created(auth);
        dao.insert(po);
        audits.publish(GitInstanceCreatedData.builder()
                .name(po.getName())
                .kind(po.getKind())
                .toEvent(ObjectRef.of(po))
        );
        return po;
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, GitInstanceUpdateForm form) {
        var po = require(id);

        po.setName(form.getName());
        po.setBaseUrls(nvl(form.getBaseUrls(), GitInstanceBaseUrls.empty()));
        po.setCmdbUid(form.getCmdbUid());
        po.setDescription(form.getDescription());

        var updated = dao.updateBasics(po, auth);
        Errors.NOT_FOUND.whenFalse(updated, "Git-instance not found: {0}", id);
        audits.publish(GitInstanceUpdatedData.builder()
                .name(po.getName())
                .toEvent(ObjectRef.of(po))
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void setAdminCredential(Long id, GitInstanceAdminInput input) {
        var po = require(id);
        Errors.BAD_REQUEST.whenFalse(po.getKind().isGitea(), "Admin credential is only used by Gitea instances");
        var credential = applyAdmin(po.getAdminCredential(), input);
        Errors.BAD_REQUEST.whenNull(credential, "adminCredential is required");
        po.setAdminCredential(credential);
        requireCompleteIfEnabled(po);
        var updated = dao.updateAdminCredential(id, credential, auth);
        Errors.NOT_FOUND.whenFalse(updated, "Git-instance not found: {0}", id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void clearAdminCredential(Long id) {
        var po = require(id);
        Errors.BAD_REQUEST.whenFalse(
                !po.getKind().isGitea() || !Boolean.TRUE.equals(po.getQuickLinkEnabled()),
                "Cannot clear admin credential while quick link is enabled"
        );
        var updated = dao.updateAdminCredential(id, null, auth);
        Errors.NOT_FOUND.whenFalse(updated, "Git-instance not found: {0}", id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void setOauthCredential(Long id, GitInstanceOauthInput input) {
        var po = require(id);
        var credential = applyOauth(po.getOauthCredential(), input);
        Errors.BAD_REQUEST.whenNull(credential, "oauthCredential is required");
        po.setOauthCredential(credential);
        requireCompleteIfEnabled(po);
        var updated = dao.updateOauthCredential(id, credential, auth);
        Errors.NOT_FOUND.whenFalse(updated, "Git-instance not found: {0}", id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void clearOauthCredential(Long id) {
        var po = require(id);
        Errors.BAD_REQUEST.whenFalse(
                !Boolean.TRUE.equals(po.getQuickLinkEnabled()),
                "Cannot clear oauth credential while quick link is enabled"
        );
        var updated = dao.updateOauthCredential(id, null, auth);
        Errors.NOT_FOUND.whenFalse(updated, "Git-instance not found: {0}", id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void setQuickLinkConfig(Long id, GitInstanceQuickLinkConfigInput input) {
        var po = require(id);
        Errors.BAD_REQUEST.whenFalse(po.getKind().isGitea(), "Quick link bot config is only used by Gitea instances");
        var config = nvl(po.getQuickLinkConfig(), new GitInstanceQuickLinkConfig());
        requireImmutableBotFields(config.getGiteaBot(), input.getGiteaBot());
        config.setGiteaBot(input.getGiteaBot());
        po.setQuickLinkConfig(config);
        requireCompleteIfEnabled(po);
        var updated = dao.updateQuickLinkConfig(id, config, auth);
        Errors.NOT_FOUND.whenFalse(updated, "Git-instance not found: {0}", id);
    }

    private static void requireImmutableBotFields(
            GitInstanceQuickLinkConfig.@Nullable GiteaBot existing,
            GitInstanceQuickLinkConfig.@Nullable GiteaBot input
    ) {
        if (existing == null) {
            return;
        }
        requireImmutableBotField(
                existing.getUsernamePrefix(), input == null ? null : input.getUsernamePrefix(), "usernamePrefix");
        requireImmutableBotField(
                existing.getEmailSuffix(), input == null ? null : input.getEmailSuffix(), "emailSuffix");
    }

    private static void requireImmutableBotField(@Nullable String existing, @Nullable String input, String field) {
        if (StringUtils.isNotBlank(existing) && !existing.equals(input)) {
            Errors.BAD_REQUEST.failed("Quick link bot {0} is immutable once configured", field);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void enableQuickLink(Long id) {
        var po = require(id);
        validateQuickLinkConfig(po);
        var updated = dao.updateQuickLinkEnabled(id, true, auth);
        Errors.NOT_FOUND.whenFalse(updated, "Git-instance not found: {0}", id);
        audits.publish(GitInstanceEnabledData.builder()
                .name(po.getName())
                .toEvent(ObjectRef.of(po))
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void disableQuickLink(Long id) {
        var po = require(id);
        var updated = dao.updateQuickLinkEnabled(id, false, auth);
        Errors.NOT_FOUND.whenFalse(updated, "Git-instance not found: {0}", id);
        audits.publish(GitInstanceDisabledData.builder()
                .name(po.getName())
                .toEvent(ObjectRef.of(po))
        );
    }

    private void validateQuickLinkConfig(GitInstancePO po) {
        var missing = GitInstanceQuickLinkReadiness.firstMissing(
                po.getKind(),
                po.getAdminCredential(),
                po.getOauthCredential(),
                po.getQuickLinkConfig()
        );
        if (missing != null) {
            Errors.BAD_REQUEST.failed(messageOf(missing));
        }
    }

    private static String messageOf(GitInstanceQuickLinkReadiness.Missing missing) {
        return switch (missing) {
            case UNSUPPORTED_KIND -> "quick link is not supported for this git instance kind";
            case OAUTH -> "oauthCredential is required";
            case OAUTH_CLIENT_ID -> "oauthCredential.clientId is required";
            case OAUTH_CLIENT_SECRET -> "oauthCredential.clientSecret is required";
            case ADMIN -> "adminCredential is required";
            case BOT -> "quickLinkConfig.giteaBot is required";
            case BOT_USERNAME_PREFIX -> "quickLinkConfig.giteaBot.usernamePrefix is required";
            case BOT_EMAIL_SUFFIX -> "quickLinkConfig.giteaBot.emailSuffix is required";
        };
    }

    private void requireCompleteIfEnabled(GitInstancePO po) {
        if (Boolean.TRUE.equals(po.getQuickLinkEnabled())) {
            validateQuickLinkConfig(po);
        }
    }

    private void applyQuickLinkConfig(GitInstancePO po,
                                        @Nullable GitInstanceAdminCreateInput admin,
                                        @Nullable GitInstanceOauthInput oauth,
                                        @Nullable GitInstanceQuickLinkConfigInput configInput) {
        if (po.getKind().isGitea()) {
            po.setAdminCredential(applyAdmin(po.getAdminCredential(), admin));
            if (configInput != null) {
                var config = nvl(po.getQuickLinkConfig(), new GitInstanceQuickLinkConfig());
                config.setGiteaBot(configInput.getGiteaBot());
                po.setQuickLinkConfig(config);
            }
        }
        po.setOauthCredential(applyOauth(po.getOauthCredential(), oauth));
    }

    private GitInstanceAdminCredential applyAdmin(@Nullable GitInstanceAdminCredential existing,
                                                  @Nullable GitInstanceAdminCredentialInput input) {
        if (input == null) {
            return existing;
        }
        var username = StringUtils.isBlank(input.getUsername())
                ? existing != null ? existing.username() : ""
                : input.getUsername();
        if (input.getAccessToken() == null || input.getAccessToken().isBlank()) {
            return existing != null
                    ? new GitInstanceAdminCredential(existing.keyRef(), username, existing.accessToken())
                    : null;
        }
        var payload = encryptUtf8(input.getAccessToken().reveal());
        return new GitInstanceAdminCredential(payload.keyRef(), username, payload.blob());
    }

    private GitInstanceOauthCredential applyOauth(@Nullable GitInstanceOauthCredential existing,
                                                  @Nullable GitInstanceOauthInput input) {
        if (input == null) {
            return existing;
        }
        var clientId = StringUtils.isBlank(input.getClientId())
                ? existing != null ? existing.clientId() : null
                : input.getClientId();
        if (clientId == null) {
            return existing;
        }
        if (input.getClientSecret() == null || input.getClientSecret().isBlank()) {
            return existing != null
                    ? new GitInstanceOauthCredential(existing.keyRef(), clientId, existing.clientSecret())
                    : null;
        }
        var payload = encryptUtf8(input.getClientSecret().reveal());
        return new GitInstanceOauthCredential(payload.keyRef(), clientId, payload.blob());
    }

    private CipherPayload encryptUtf8(String plaintext) {
        try {
            return cipher.encryptUtf8(plaintext, CIPHER_KEY_ID);
        } catch (CryptoException e) {
            log.error("[Repo] Failed to encrypt git-instance admin access token", e);
            throw new IllegalStateException("Failed to encrypt git-instance admin access token", e);
        }
    }
}
