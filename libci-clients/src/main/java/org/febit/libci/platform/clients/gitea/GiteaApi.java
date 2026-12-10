/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.springframework.http.MediaType;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@UtilityClass
public class GiteaApi {

    public static final String REPOS = "/api/v1/repos";
    public static final String USER = "/api/v1/user";
    public static final String USERS = "/api/v1/users";
    public static final String ADMIN_USERS = "/api/v1/admin/users";
    public static final String OAUTH = "/login/oauth";

    public static final String ACCEPT_JSON = MediaType.APPLICATION_JSON_VALUE;

    public static String authorizeUrl(
            String baseUrl, String clientId, String scope, @Nullable String redirectUri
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
        return b.append("&code_challenge_method=S256").toString();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
