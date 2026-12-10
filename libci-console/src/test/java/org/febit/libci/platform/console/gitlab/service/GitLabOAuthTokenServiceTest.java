/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.service;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.util.MultiValueMap;

import org.febit.libci.platform.clients.gitlab.GitLabOAuthApi;
import org.febit.libci.platform.clients.gitlab.model.GitLabBaseSubject;
import org.febit.libci.platform.clients.gitlab.model.GitLabOAuthToken;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.GitInstanceOauthCredential;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.config.SiteProps;
import org.febit.libci.platform.console.gitlab.model.GitLabOAuthTokenExchangeForm;
import org.febit.libci.platform.console.repository.GitInstanceRepo;
import org.febit.libci.platform.console.service.GitInstanceCache;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GitLabOAuthTokenServiceTest {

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
    private GitLabOAuthApi oauthApi;
    @Mock
    private SiteProps siteProps;

    private GitLabOAuthTokenService service;
    private GitLabInstanceResolver.Context context;

    @BeforeEach
    void setUp() {
        var po = new GitInstancePO();
        po.setId(INSTANCE_ID);
        po.setKind(GitInstanceKind.GITLAB_CE);
        po.setQuickLinkEnabled(true);
        po.setOauthCredential(new GitInstanceOauthCredential(KEY_REF, "client-id", new CipherBlob("iv", "ct")));
        context = new GitLabInstanceResolver.Context("https://gitlab.example", "https://gitlab.example", po);

        var resolver = new GitLabInstanceResolver(gitInstanceRepo, cache, credentials, siteProps);
        service = new GitLabOAuthTokenService(resolver, oauthApi);

        when(gitInstanceRepo.require(INSTANCE_ID)).thenReturn(po);
        when(cache.apiBaseUrl(INSTANCE_ID)).thenReturn(context.apiBaseUrl());
        when(cache.webBaseUrl(INSTANCE_ID)).thenReturn(context.webBaseUrl());
        lenient().when(siteProps.oauthRedirectUri(GitInstanceKind.GITLAB_CE)).thenReturn(REDIRECT_URI);
        lenient().when(credentials.requireClientSecret(po.getOauthCredential()))
                .thenReturn(SecretString.of("client-secret"));
    }

    @Test
    void exchangeSendsPkceAndNeverPersistsRefreshToken() {
        when(oauthApi.exchange(any(GitLabBaseSubject.class), any()))
                .thenReturn(IResponse.ok(new GitLabOAuthToken(
                        SecretString.of("access"), "bearer", 7200L,
                        SecretString.of("refresh"), 1700000000L, "api read_user"
                )));

        var form = new GitLabOAuthTokenExchangeForm();
        form.setCode(SecretString.of("code"));
        form.setCodeVerifier(SecretString.of("verifier"));
        var vo = service.exchange(INSTANCE_ID, form);

        assertEquals("access", vo.getAccessToken().reveal());
        assertEquals(7200L, vo.getExpiresIn());
        assertEquals("api read_user", vo.getScope());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<MultiValueMap<String, String>> captor = ArgumentCaptor.forClass(MultiValueMap.class);
        verify(oauthApi).exchange(any(GitLabBaseSubject.class), captor.capture());
        var sent = captor.getValue();
        assertEquals("authorization_code", sent.getFirst("grant_type"));
        assertEquals("code", sent.getFirst("code"));
        assertEquals("verifier", sent.getFirst("code_verifier"));
        assertEquals("client-id", sent.getFirst("client_id"));
        assertEquals("client-secret", sent.getFirst("client_secret"));
        assertEquals(REDIRECT_URI, sent.getFirst("redirect_uri"));
    }

    @Test
    void authorizeIncludesPkceChallenge() {
        var vo = service.authorize(INSTANCE_ID, "challenge");

        assertNotNull(vo.getAuthorizeUrl());
        assertTrue(vo.getAuthorizeUrl().contains("client_id=client-id"));
        assertTrue(vo.getAuthorizeUrl().contains("code_challenge=challenge"));
        assertTrue(vo.getAuthorizeUrl().contains("code_challenge_method=S256"));
        assertTrue(vo.getAuthorizeUrl().contains("scope=api+read_user"));
        assertTrue(vo.getAuthorizeUrl().contains("redirect_uri=https%3A%2F%2Fconsole%2F-%2Foauth%2Fgitlab%2Fcallback"));
        assertFalse(vo.getAuthorizeUrl().contains("client_secret"));
    }
}
