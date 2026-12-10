/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.web.service.invoker.HttpRequestValues;

import org.febit.libci.platform.clients.gitlab.GitLabTokenType;
import org.febit.libci.platform.clients.gitlab.model.GitLabBaseSubject;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectSubject;
import org.febit.libci.platform.common.security.SecretString;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class GitLabSubjectArgumentResolverTest {

    private final GitLabSubjectArgumentResolver resolver = new GitLabSubjectArgumentResolver();

    @SuppressWarnings("unused")
    interface SampleApi {
        void call(Object arg);
    }

    private static MethodParameter param() {
        try {
            return new MethodParameter(SampleApi.class.getMethod("call", Object.class), 0);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void returnsFalseForNonSubjectArgument() {
        assertFalse(resolver.resolve("not-a-subject", param(), HttpRequestValues.builder()));
    }

    @Test
    void setsProjectVariableAndPrivateTokenHeader() {
        var subject = GitLabProjectSubject.builder()
                .baseUrl("https://gitlab.example.com")
                .privateToken(SecretString.of("secret"))
                .project("group/project")
                .build();
        var builder = HttpRequestValues.builder();

        assertTrue(resolver.resolve(subject, param(), builder));

        var values = builder.build();
        assertThat(values.getUriVariables()).containsEntry("project", "group/project");
        assertEquals("secret", values.getHeaders().getFirst("PRIVATE-TOKEN"));
    }

    @Test
    void usesJobTokenHeader() {
        var subject = GitLabBaseSubject.builder()
                .baseUrl("https://gitlab.example.com")
                .jobToken(SecretString.of("job-secret"))
                .build();
        var builder = HttpRequestValues.builder();

        assertTrue(resolver.resolve(subject, param(), builder));

        assertEquals("job-secret", builder.build().getHeaders().getFirst("JOB-TOKEN"));
    }

    @Test
    void usesBearerHeaderForOAuthToken() {
        var subject = GitLabBaseSubject.builder()
                .baseUrl("https://gitlab.example.com")
                .token(SecretString.of("oauth-secret"))
                .tokenType(GitLabTokenType.BEARER)
                .build();
        var builder = HttpRequestValues.builder();

        assertTrue(resolver.resolve(subject, param(), builder));

        assertEquals("Bearer oauth-secret", builder.build().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
    }

    @Test
    void omitsAuthHeaderWhenTokenIsAbsent() {
        var subject = GitLabBaseSubject.builder().baseUrl("https://gitlab.example.com").build();
        var builder = HttpRequestValues.builder();

        assertTrue(resolver.resolve(subject, param(), builder));

        assertNull(builder.build().getHeaders().getFirst("PRIVATE-TOKEN"));
    }
}
