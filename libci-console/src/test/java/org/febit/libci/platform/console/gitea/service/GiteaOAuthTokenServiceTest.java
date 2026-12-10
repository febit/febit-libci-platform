/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.service;

import org.febit.lang.jackson.JacksonUtils;
import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.clients.gitea.GiteaOAuthApi;
import org.febit.libci.platform.clients.gitea.model.GiteaOAuthToken;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.GitInstanceOauthCredential;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.config.SiteProps;
import org.febit.libci.platform.console.gitea.model.GiteaOAuthTokenExchangeForm;
import org.febit.libci.platform.console.repository.GitInstanceRepo;
import org.febit.libci.platform.console.service.GitInstanceCache;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.febit.common.test.jsonpath.JsonPathAssert.assertJsonPath;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GiteaOAuthTokenServiceTest {

    private static final Long INSTANCE_ID = 9101L;
    private static final CryptoKeyRef KEY_REF = new CryptoKeyRef("git-instance", "v1");
    private static final String REDIRECT_URI = "https://console/-/oauth/gitea/callback";

    @Mock
    private GitInstanceRepo gitInstanceRepo;
    @Mock
    private GitInstanceCache cache;
    @Mock
    private GiteaInstanceCredentialResolver credentialResolver;
    @Mock
    private GiteaOAuthApi oauthApi;
    @Mock
    private SiteProps siteProps;

    private GiteaQuickLinkResolver resolver;
    private GiteaOAuthTokenService service;

    @BeforeEach
    void setUp() {
        resolver = new GiteaQuickLinkResolver(gitInstanceRepo, cache, credentialResolver, siteProps);
        service = new GiteaOAuthTokenService(resolver, oauthApi);
        lenient().when(siteProps.oauthRedirectUri(GitInstanceKind.GITEA_CE)).thenReturn(REDIRECT_URI);
    }

    private static GiteaQuickLinkResolver.Context context(String baseUrl, String clientId) {
        return context(baseUrl, clientId, new CipherBlob("iv", "ct"));
    }

    private static GiteaQuickLinkResolver.Context context(
            String baseUrl, String clientId, CipherBlob clientSecret
    ) {
        var po = new GitInstancePO();
        po.setId(INSTANCE_ID);
        po.setKind(GitInstanceKind.GITEA_CE);
        po.setQuickLinkEnabled(true);
        po.setOauthCredential(new GitInstanceOauthCredential(KEY_REF, clientId, clientSecret));
        return new GiteaQuickLinkResolver.Context(baseUrl, baseUrl, po);
    }

    private void stubRequire(GiteaQuickLinkResolver.Context context) {
        when(gitInstanceRepo.require(INSTANCE_ID)).thenReturn(context.po());
        when(cache.apiBaseUrl(INSTANCE_ID)).thenReturn(context.apiBaseUrl());
        when(cache.webBaseUrl(INSTANCE_ID)).thenReturn(context.webBaseUrl());
    }

    private static GiteaOAuthTokenExchangeForm exchangeForm() {
        var form = new GiteaOAuthTokenExchangeForm();
        form.setCode(SecretString.of("code-1"));
        form.setCodeVerifier(SecretString.of("verifier-1"));
        return form;
    }

    private String authorizeUrl(GiteaQuickLinkResolver.Context context) {
        stubRequire(context);
        return service.authorize(INSTANCE_ID).getAuthorizeUrl();
    }

    @Test
    void authorize_buildsStaticPkceUrl() {
        var url = authorizeUrl(context("https://gitea.example.com", "client-1"));

        assertThat(url)
                .startsWith("https://gitea.example.com/login/oauth/authorize?response_type=code")
                .contains("&client_id=client-1")
                .contains("&redirect_uri=https%3A%2F%2Fconsole%2F-%2Foauth%2Fgitea%2Fcallback")
                .contains("&scope=read%3Arepository+write%3Arepository+read%3Auser")
                .endsWith("&code_challenge_method=S256");
    }

    @Test
    void authorize_stripsTrailingSlashOfBaseUrl() {
        var url = authorizeUrl(context("https://gitea.example.com/", "client-1"));

        assertThat(url).startsWith("https://gitea.example.com/login/oauth/authorize");
        assertThat(url).doesNotContain("//login");
    }

    @Test
    void authorize_usesSystemRedirectUri() {
        var url = authorizeUrl(context("https://gitea.example.com", "client-1"));

        assertThat(url).contains("&redirect_uri=https%3A%2F%2Fconsole%2F-%2Foauth%2Fgitea%2Fcallback");
    }

    @Test
    void authorize_encodesClientId() {
        var url = authorizeUrl(context("https://gitea.example.com", "client 1"));

        assertThat(url).contains("&client_id=client+1");
    }

    @Test
    void authorize_neverLeaksClientSecret() {
        var context = context("https://gitea.example.com", "client-1", new CipherBlob("iv", "secret-ct"));

        var url = authorizeUrl(context);

        assertThat(url).doesNotContain("client_secret");
        assertThat(url).doesNotContain("secret-ct");
    }

    @Test
    void exchangeFormKeepsStringWire() {
        var form = JacksonUtils.parse("""
                {
                    "code": "code-1",
                    "codeVerifier": "verifier-1"
                }""", GiteaOAuthTokenExchangeForm.class);

        assertThat(form.getCode().reveal()).isEqualTo("code-1");
        assertThat(form.getCodeVerifier().reveal()).isEqualTo("verifier-1");
        assertJsonPath(JacksonUtils.toNamedMap(form))
                .isEqualTo("$.code", "code-1")
                .isEqualTo("$.codeVerifier", "verifier-1");
    }

    @Test
    void exchange_delegatesTokenRequestToClient() {
        var context = context("https://gitea.example.com", "client-1");
        stubRequire(context);
        when(credentialResolver.requireClientSecret(context.po().getOauthCredential())).thenReturn(SecretString.of("secret-1"));
        when(oauthApi.exchange(any(), any())).thenReturn(IResponse.ok(200, "OK", null,
                new GiteaOAuthToken(SecretString.of("access-1"), "Bearer", 3600L, "read:user")));

        var vo = service.exchange(INSTANCE_ID, exchangeForm());

        assertThat(vo.getAccessToken().reveal()).isEqualTo("access-1");
        assertThat(vo.getExpiresIn()).isEqualTo(3600L);
        assertThat(vo.getTokenType()).isEqualTo("Bearer");
        assertThat(vo.getScope()).isEqualTo("read:user");
        verify(oauthApi).exchange(any(), argThat(form ->
                "authorization_code".equals(form.getFirst("grant_type"))
                        && "code-1".equals(form.getFirst("code"))
                        && "verifier-1".equals(form.getFirst("code_verifier"))
                        && "client-1".equals(form.getFirst("client_id"))
                        && "secret-1".equals(form.getFirst("client_secret"))
                        && REDIRECT_URI.equals(form.getFirst("redirect_uri"))
        ));
    }

    @Test
    void exchange_fillsScopeWhenGiteaReturnsNone() {
        var context = context("https://gitea.example.com", "client-1");
        stubRequire(context);
        when(credentialResolver.requireClientSecret(context.po().getOauthCredential())).thenReturn(SecretString.of("secret-1"));
        when(oauthApi.exchange(any(), any())).thenReturn(IResponse.ok(200, "OK", null,
                new GiteaOAuthToken(SecretString.of("access-1"), "bearer", 3600L, null)));

        var vo = service.exchange(INSTANCE_ID, exchangeForm());

        assertThat(vo.getScope()).isEqualTo("read:repository write:repository read:user");
    }

    @Test
    void exchange_fillsScopeWhenGiteaReturnsBlank() {
        var context = context("https://gitea.example.com", "client-1");
        stubRequire(context);
        when(credentialResolver.requireClientSecret(context.po().getOauthCredential())).thenReturn(SecretString.of("secret-1"));
        when(oauthApi.exchange(any(), any())).thenReturn(IResponse.ok(200, "OK", null,
                new GiteaOAuthToken(SecretString.of("access-1"), "bearer", 3600L, "  ")));

        var vo = service.exchange(INSTANCE_ID, exchangeForm());

        assertThat(vo.getScope()).isEqualTo("read:repository write:repository read:user");
    }

    @Test
    void exchange_usesSystemRedirectUri() {
        var context = context("https://gitea.example.com", "client-1");
        stubRequire(context);
        when(credentialResolver.requireClientSecret(context.po().getOauthCredential())).thenReturn(SecretString.of("secret-1"));
        when(oauthApi.exchange(any(), any())).thenReturn(IResponse.ok(200, "OK", null,
                new GiteaOAuthToken(SecretString.of("access-1"), "Bearer", 3600L, "read:user")));

        service.exchange(INSTANCE_ID, exchangeForm());

        verify(oauthApi).exchange(any(), argThat(form -> REDIRECT_URI.equals(form.getFirst("redirect_uri"))));
    }

    @Test
    void exchange_translatesUpstreamFailure() {
        var context = context("https://gitea.example.com", "client-1");
        stubRequire(context);
        when(credentialResolver.requireClientSecret(context.po().getOauthCredential())).thenReturn(SecretString.of("secret-1"));
        when(oauthApi.exchange(any(), any())).thenReturn(
                IResponse.failed(400, "BAD_REQUEST", "invalid code"));

        assertThatThrownBy(() -> service.exchange(INSTANCE_ID, exchangeForm()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Gitea OAuth token exchange failed (400): invalid code");
    }
}
