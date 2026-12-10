/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.libci.platform.clients.gitea.model.GiteaBaseSubject;
import org.febit.libci.platform.clients.gitea.model.GiteaRepoSubject;
import org.febit.libci.platform.common.security.SecretString;

public final class GiteaApiTestFixtures {

    public static final String BASE_URL = "https://gitea.example.com";
    public static final String TOKEN = "tok-1";
    public static final String OWNER = "octocat";
    public static final String REPO = "hello-world";

    private GiteaApiTestFixtures() {
    }

    public static GiteaSubject baseSubject() {
        return GiteaBaseSubject.builder().baseUrl(BASE_URL).accessToken(SecretString.of(TOKEN)).build();
    }

    public static GiteaSubject baseSubject(String token) {
        return GiteaBaseSubject.builder().baseUrl(BASE_URL).accessToken(SecretString.ofNullable(token)).build();
    }

    public static GiteaSubject.WithRepo repoSubject() {
        return repoSubject(TOKEN);
    }

    public static GiteaSubject.WithRepo repoSubject(String token) {
        return GiteaRepoSubject.builder()
                .baseUrl(BASE_URL)
                .token(SecretString.ofNullable(token))
                .tokenType(GiteaTokenType.ACCESS)
                .owner(OWNER)
                .repo(REPO)
                .build();
    }
}
