/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.febit.libci.platform.clients.gitlab.model.GitLabBaseSubject;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectSubject;
import org.febit.libci.platform.common.security.SecretString;

import lombok.experimental.UtilityClass;

@UtilityClass
public class GitLabApiTestFixtures {

    public static final String BASE_URL = "https://gitlab.example.com";
    public static final String PROJECT = "octocat/hello-world";
    public static final String ENCODED_PROJECT = "octocat%2Fhello-world";

    public static GitLabBaseSubject baseSubject() {
        return GitLabBaseSubject.builder()
                .baseUrl(BASE_URL)
                .privateToken(SecretString.of("secret"))
                .build();
    }

    public static GitLabProjectSubject projectSubject() {
        return GitLabProjectSubject.builder()
                .baseUrl(BASE_URL)
                .privateToken(SecretString.of("secret"))
                .project(PROJECT)
                .build();
    }

    public static GitLabProjectSubject numericProjectSubject() {
        return GitLabProjectSubject.builder()
                .baseUrl(BASE_URL)
                .privateToken(SecretString.of("secret"))
                .project("42")
                .build();
    }
}
