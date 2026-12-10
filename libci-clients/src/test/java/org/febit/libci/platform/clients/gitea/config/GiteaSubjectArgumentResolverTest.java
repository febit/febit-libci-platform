/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.web.service.invoker.HttpRequestValues;

import org.febit.libci.platform.clients.gitea.GiteaTokenType;
import org.febit.libci.platform.clients.gitea.model.GiteaBaseSubject;
import org.febit.libci.platform.clients.gitea.model.GiteaRepoSubject;
import org.febit.libci.platform.common.security.SecretString;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.baseSubject;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.repoSubject;
import static org.junit.jupiter.api.Assertions.*;

class GiteaSubjectArgumentResolverTest {

    private final GiteaSubjectArgumentResolver resolver = new GiteaSubjectArgumentResolver();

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
        var builder = HttpRequestValues.builder();

        boolean handled = resolver.resolve("not-a-subject", param(), builder);
        assertFalse(handled);
    }

    @Test
    void setsBaseUrlOwnerRepoAndAuthForWithRepoSubject() {
        var subject = repoSubject();
        var builder = HttpRequestValues.builder();

        assertTrue(resolver.resolve(subject, param(), builder));

        var values = builder.build();
        assertThat(values.getUriVariables())
                .containsEntry("owner", "octocat")
                .containsEntry("repo", "hello-world");
        // Gitea auth header for token type TOKEN: "token <value>".
        assertEquals("token tok-1", values.getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
    }

    @Test
    void usesBearerSchemeForBearerTokenType() {
        var subject = GiteaRepoSubject.builder()
                .baseUrl("https://gitea.example.com")
                .token(SecretString.of("tok-1"))
                .tokenType(GiteaTokenType.BEARER)
                .owner("octocat")
                .repo("hello-world")
                .build();
        var builder = HttpRequestValues.builder();

        assertTrue(resolver.resolve(subject, param(), builder));

        assertEquals("Bearer tok-1", builder.build().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
    }

    @Test
    void omitsAuthHeaderAndRepoVarsForPlainSubjectWithoutToken() {
        var subject = baseSubject(null);
        var builder = HttpRequestValues.builder();

        assertTrue(resolver.resolve(subject, param(), builder));

        var values = builder.build();
        assertNull(values.getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
        assertThat(values.getUriVariables()).doesNotContainKey("owner").doesNotContainKey("repo");
    }

    @Test
    void subjectsRedactTokenInToString() {
        var raw = "super-secret-token";
        var secret = SecretString.of(raw);
        var base = GiteaBaseSubject.builder().baseUrl("https://gitea.example.com").token(secret).build();
        var repo = GiteaRepoSubject.builder()
                .baseUrl("https://gitea.example.com")
                .token(secret)
                .owner("octocat")
                .repo("hello-world")
                .build();

        assertThat(base.toString()).doesNotContain(raw).contains("<redacted>");
        assertThat(repo.toString()).doesNotContain(raw).contains("<redacted>");
    }

}
