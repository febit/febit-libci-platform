/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.springframework.http.MediaType;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@UtilityClass
public class GitLabApi {

    public static final String API = "/api/v4";
    public static final String PROJECTS = API + "/projects";
    public static final String USERS = API + "/users";
    public static final String PERSONAL_ACCESS_TOKENS = API + "/personal_access_tokens";
    public static final String OAUTH = "/oauth";

    public static final String ACCEPT_JSON = MediaType.APPLICATION_JSON_VALUE;

    public static String authorizeUrl(
            String baseUrl,
            String clientId,
            String scope,
            @Nullable String redirectUri
    ) {
        return authorizeUrl(baseUrl, clientId, scope, redirectUri, null, null);
    }

    public static String authorizeUrl(
            String baseUrl,
            String clientId,
            String scope,
            @Nullable String redirectUri,
            @Nullable String state,
            @Nullable String codeChallenge
    ) {
        var base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        var b = new StringBuilder(base)
                .append(OAUTH)
                .append("/authorize?response_type=code")
                .append("&client_id=")
                .append(encode(clientId));
        if (redirectUri != null && !redirectUri.isBlank()) {
            b.append("&redirect_uri=").append(encode(redirectUri));
        }
        if (!scope.isBlank()) {
            b.append("&scope=").append(encode(scope));
        }
        if (state != null && !state.isBlank()) {
            b.append("&state=").append(encode(state));
        }
        if (codeChallenge != null && !codeChallenge.isBlank()) {
            b.append("&code_challenge=").append(encode(codeChallenge))
                    .append("&code_challenge_method=S256");
        }
        return b.toString();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
