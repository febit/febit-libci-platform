/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.service;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;

import org.febit.libci.platform.clients.gitea.GiteaApi;
import org.febit.libci.platform.clients.gitea.GiteaOAuthApi;
import org.febit.libci.platform.clients.gitea.model.GiteaBaseSubject;
import org.febit.libci.platform.clients.gitea.model.GiteaOAuthToken;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.gitea.model.GiteaOAuthAuthorizeVO;
import org.febit.libci.platform.console.gitea.model.GiteaOAuthTokenExchangeForm;
import org.febit.libci.platform.console.gitea.model.GiteaOAuthTokenVO;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Tokens must never be persisted or held in session state, and {@code refresh_token} must never reach the frontend.
 */
@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class GiteaOAuthTokenService {

    private static final List<String> REQUIRED_SCOPES = List.of(
            "read:repository",
            "write:repository",
            "read:user"
    );

    private final GiteaQuickLinkResolver resolver;
    private final GiteaOAuthApi oauthApi;

    private GiteaOAuthToken requestToken(TokenRequest request) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "authorization_code");
        form.add("code", request.code().reveal());
        form.add("code_verifier", request.codeVerifier().reveal());
        form.add("client_id", request.clientId());
        form.add("client_secret", request.clientSecret().reveal());
        if (request.redirectUri() != null && !request.redirectUri().isBlank()) {
            form.add("redirect_uri", request.redirectUri());
        }

        var response = oauthApi.exchange(
                GiteaBaseSubject.builder().baseUrl(request.apiBaseUrl()).build(),
                form
        );
        if (response.isFailed()) {
            log.error(
                    "[Gitea] OAuth token exchange failed instance={} status={} message={}",
                    request.apiBaseUrl(), response.getStatus(), response.getMessage()
            );
            throw Errors.BAD_REQUEST.exception(
                    "Gitea OAuth token exchange failed ({0}): {1}",
                    response.getStatus(), response.getMessage()
            );
        }
        var token = response.getData();
        Errors.BAD_REQUEST.whenNull(token, "Gitea returned empty token");
        return token;
    }

    private static GiteaOAuthTokenVO toVo(GiteaOAuthToken token) {
        var vo = new GiteaOAuthTokenVO();
        vo.setAccessToken(token.accessToken());
        vo.setExpiresIn(token.expiresIn());
        vo.setTokenType(token.tokenType());
        var scope = token.scope();
        vo.setScope(scope == null || scope.isBlank() ? String.join(" ", REQUIRED_SCOPES) : scope);
        return vo;
    }

    public GiteaOAuthTokenVO exchange(Long gitInstanceId, GiteaOAuthTokenExchangeForm form) {
        var instance = resolver.require(gitInstanceId);
        var oauth = resolver.requireOauth(instance);
        var clientSecret = resolver.requireClientSecret(instance);
        var token = requestToken(new TokenRequest(
                instance.apiBaseUrl(),
                oauth.clientId(),
                clientSecret,
                form.getCode(),
                form.getCodeVerifier(),
                oauth.redirectUri()
        ));
        return toVo(token);
    }

    /**
     * Static parameters only, and {@code client_secret} must never reach the frontend.
     */
    public GiteaOAuthAuthorizeVO authorize(Long gitInstanceId) {
        var instance = resolver.require(gitInstanceId);
        var oauth = resolver.requireOauth(instance);
        var vo = new GiteaOAuthAuthorizeVO();
        vo.setAuthorizeUrl(GiteaApi.authorizeUrl(
                instance.webBaseUrl(), oauth.clientId(),
                String.join(" ", REQUIRED_SCOPES), oauth.redirectUri()
        ));
        return vo;
    }

    private record TokenRequest(
            String apiBaseUrl,
            String clientId,
            SecretString clientSecret,
            SecretString code,
            SecretString codeVerifier,
            @Nullable String redirectUri
    ) {
    }
}
