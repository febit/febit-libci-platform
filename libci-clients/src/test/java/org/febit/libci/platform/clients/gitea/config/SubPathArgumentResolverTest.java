/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.invoker.HttpRequestValues;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.clients.gitea.GiteaSubject;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.libci.platform.clients.gitea.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.repoSubject;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SubPathArgumentResolverTest {

    private final SubPathArgumentResolver resolver = new SubPathArgumentResolver();

    @SuppressWarnings("unused")
    interface SampleApi {
        void subPath(@SubPath String arg);

        void plain(String arg);
    }

    @SuppressWarnings("unused")
    @HttpExchange("/api/v1/repos")
    interface SampleSubPathApi {
        @GetExchange("/{owner}/{repo}/raw")
        byte[] get(GiteaSubject.WithRepo repo, @SubPath String path);
    }

    private static MethodParameter subPathParam() {
        return param("subPath");
    }

    private static MethodParameter plainParam() {
        return param("plain");
    }

    private static MethodParameter param(String name) {
        try {
            return new MethodParameter(SampleApi.class.getMethod(name, String.class), 0);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    @TableTest("""
            Scenario                                | subPath             | uriTemplate                                | expectUri                                          | expectThrows
            appends to template end                 | .libci/ci.yml       | /api/v1/repos/{owner}/{repo}/raw           | /api/v1/repos/{owner}/{repo}/raw/.libci/ci.yml     | false
            does not duplicate slash                | already/slashed     | /api/v1/repos/                             | /api/v1/repos/already/slashed                      | false
            adds slash when template lacks one      | no/slash            | /api/v1/repos                              | /api/v1/repos/no/slash                             | false
            preserves query string                  | a/b.yml             | /api/v1/repos/{owner}/{repo}/raw?ref={ref} | /api/v1/repos/{owner}/{repo}/raw/a/b.yml?ref={ref} | false
            rejects null sub path                  |                     | /api/v1/repos/                             |                                                    | true
            rejects blank sub path                 | ""                  | /api/v1/repos/                             |                                                    | true
            rejects whitespace sub path            | "   "               | /api/v1/repos/                             |                                                    | true
            normalizes single dots                  | ./a/./b             | /api/v1/repos/raw                          | /api/v1/repos/raw/a/b                              | false
            resolves internal dot dot               | a/b/../c            | /api/v1/repos/raw                          | /api/v1/repos/raw/a/c                              | false
            dot dot to empty appends trailing slash | foo/..              | /api/v1/repos/raw                          | /api/v1/repos/raw/                                 | false
            rejects traversal                       | ../secret           | /api/v1/repos/                             |                                                    | true
            rejects absolute path                   | /etc/passwd         | /api/v1/repos/                             |                                                    | true
            rejects escaping traversal              | a/../../b           | /api/v1/repos/                             |                                                    | true
            rejects windows drive prefix            | C:/windows/system32 | /api/v1/repos/                             |                                                    | true
            rejects unc path                        | //server/share      | /api/v1/repos/                             |                                                    | true
            rejects traversal without template      | ../a                |                                            |                                                    | true
            encodes query separator                 | a?ref=main          | /api/v1/repos/raw                          | /api/v1/repos/raw/a%3Fref=main                     | false
            encodes fragment separator              | a#frag              | /api/v1/repos/raw                          | /api/v1/repos/raw/a%23frag                         | false
            encodes space inside a segment          | dir/a b.txt         | /api/v1/repos/raw                          | /api/v1/repos/raw/dir/a%20b.txt                    | false
            encodes literal percent                 | a%2Fb               | /api/v1/repos/raw                          | /api/v1/repos/raw/a%252Fb                          | false
            """)
    void resolvesSubPath(String subPath, String uriTemplate, String expectUri, boolean expectThrows) {
        var builder = HttpRequestValues.builder();
        if (uriTemplate != null) {
            builder.setUriTemplate(uriTemplate);
        }
        if (expectThrows) {
            assertThrows(IllegalArgumentException.class, () -> resolver.resolve(subPath, subPathParam(), builder),
                    "subPath=" + subPath);
            return;
        }
        assertThat(resolver.resolve(subPath, subPathParam(), builder)).as("subPath=%s", subPath).isTrue();
        assertThat(builder.getUriTemplate()).as("subPath=%s", subPath).isEqualTo(expectUri);
    }

    @Test
    void doesNotHandleParametersWithoutAnnotation() {
        var builder = HttpRequestValues.builder();
        builder.setUriTemplate("/api/v1/repos/");
        assertFalse(resolver.resolve("x", plainParam(), builder));
    }

    @Test
    void usesToStringOfNonStringArgument() {
        var builder = HttpRequestValues.builder();
        builder.setUriTemplate("/api/v1/repos/raw");
        Object arg = new Object() {
            @Override
            public String toString() {
                return ".libci/ci.yml";
            }
        };
        assertTrue(resolver.resolve(arg, subPathParam(), builder));
        assertEquals("/api/v1/repos/raw/.libci/ci.yml", builder.getUriTemplate());
    }

    @Test
    void appendsSubPathInRealExchangeFlow() {
        var mocked = mockApi(SampleSubPathApi.class);
        var api = mocked.v1();
        var server = mocked.v2();
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/raw/.libci/ci.yml"))
                .andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));

        api.get(repoSubject(), ".libci/ci.yml");

        server.verify();
    }

    @Test
    void rejectsTraversalInRealExchangeFlow() {
        var mocked = mockApi(SampleSubPathApi.class);
        var api = mocked.v1();
        assertThrows(IllegalArgumentException.class, () -> api.get(repoSubject(), "../secret"));
    }
}
