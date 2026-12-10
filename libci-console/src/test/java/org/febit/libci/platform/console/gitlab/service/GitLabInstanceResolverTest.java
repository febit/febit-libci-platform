/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.service;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.GitInstanceOauthCredential;
import org.febit.libci.platform.console.config.SiteProps;
import org.febit.libci.platform.console.repository.GitInstanceRepo;
import org.febit.libci.platform.console.service.GitInstanceCache;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitLabInstanceResolverTest {

    private static final Long INSTANCE_ID = 33L;
    private static final CryptoKeyRef KEY_REF = new CryptoKeyRef("git-instance", "v1");
    private static final String REDIRECT_URI = "https://console/-/oauth/gitlab/callback";

    @Mock
    private GitInstanceRepo gitInstanceRepo;
    @Mock
    private GitInstanceCache cache;
    @Mock
    private GitLabInstanceCredentialResolver credentials;
    @Mock
    private SiteProps siteProps;

    @InjectMocks
    private GitLabInstanceResolver resolver;

    private static GitInstancePO instance(GitInstanceKind kind, boolean quickLinkEnabled) {
        var po = new GitInstancePO();
        po.setId(INSTANCE_ID);
        po.setKind(kind);
        po.setQuickLinkEnabled(quickLinkEnabled);
        return po;
    }

    @Test
    void acceptsEnabledGitLabInstance() {
        when(gitInstanceRepo.require(INSTANCE_ID)).thenReturn(instance(GitInstanceKind.GITLAB_CE, true));
        when(cache.apiBaseUrl(INSTANCE_ID)).thenReturn("https://gitlab.example");
        when(cache.webBaseUrl(INSTANCE_ID)).thenReturn("https://gitlab.web.example");

        var context = resolver.require(INSTANCE_ID);

        assertEquals("https://gitlab.example", context.apiBaseUrl());
        assertEquals("https://gitlab.web.example", context.webBaseUrl());
    }

    @Test
    void rejectsInstanceWithoutQuickLink() {
        when(gitInstanceRepo.require(INSTANCE_ID)).thenReturn(instance(GitInstanceKind.GITLAB_CE, false));

        var error = assertThrows(BusinessException.class, () -> resolver.require(INSTANCE_ID));

        assertTrue(error.getMessage().contains("does not enable quick link"));
    }

    @Test
    void requireOauthUsesSystemRedirectInsteadOfStoredConfig() {
        var po = instance(GitInstanceKind.GITLAB_CE, true);
        po.setOauthCredential(new GitInstanceOauthCredential(KEY_REF, "client-id", new CipherBlob("iv", "ct")));
        when(gitInstanceRepo.require(INSTANCE_ID)).thenReturn(po);
        when(cache.apiBaseUrl(INSTANCE_ID)).thenReturn("https://gitlab.example");
        when(cache.webBaseUrl(INSTANCE_ID)).thenReturn("https://gitlab.example");
        when(siteProps.oauthRedirectUri(GitInstanceKind.GITLAB_CE)).thenReturn(REDIRECT_URI);

        var access = resolver.requireOauth(resolver.require(INSTANCE_ID));

        assertEquals("client-id", access.clientId());
        assertEquals(REDIRECT_URI, access.redirectUri());
    }

    @Test
    void rejectsNonGitLabInstance() {
        when(gitInstanceRepo.require(INSTANCE_ID)).thenReturn(instance(GitInstanceKind.GITEA_CE, true));

        var error = assertThrows(BusinessException.class, () -> resolver.require(INSTANCE_ID));

        assertTrue(error.getMessage().contains("is not a GitLab instance"));
    }
}
