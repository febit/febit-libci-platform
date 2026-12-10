/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.config;

import org.febit.common.rest.client.service.RequestParamFormArgumentResolver;
import org.febit.common.rest.client.service.annotation.RequestParamForm;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.service.invoker.HttpRequestValues;

import org.febit.libci.platform.clients.gitea.model.GiteaCommitFilter;
import org.febit.libci.platform.clients.gitea.model.GiteaPullRequestFilter;
import org.febit.libci.platform.clients.gitea.model.GiteaRepoFilter;
import org.febit.libci.platform.clients.gitea.model.GiteaUserFilter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class RequestParamFormArgumentResolverTest {

    private final RequestParamFormArgumentResolver resolver =
            RequestParamFormArgumentResolver.create(JsonMapperHolder.MAPPER);

    @SuppressWarnings("unused")
    interface SampleApi {
        void call(@RequestParamForm GiteaRepoFilter filter);
    }

    @SuppressWarnings("unused")
    interface CommitApi {
        void call(@RequestParamForm GiteaCommitFilter filter);
    }

    @SuppressWarnings("unused")
    interface PullRequestApi {
        void call(@RequestParamForm GiteaPullRequestFilter filter);
    }

    @SuppressWarnings("unused")
    interface UserApi {
        void call(@RequestParamForm GiteaUserFilter filter);
    }

    @SuppressWarnings("unused")
    interface PlainApi {
        void call(Object arg);
    }

    private static MultiValueMap<String, String> requestParamsOf(HttpRequestValues.Builder builder) {
        var params = new LinkedMultiValueMap<String, String>();
        builder.configureRequestParams(params::addAll);
        return params;
    }

    private static MethodParameter param(Class<?> apiType, Class<?> filterType) {
        try {
            return new MethodParameter(apiType.getMethod("call", filterType), 0);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    private static MethodParameter nonAnnotatedParam() {
        try {
            return new MethodParameter(PlainApi.class.getMethod("call", Object.class), 0);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void repoFilterMapsRenamedParams() {
        var filter = GiteaRepoFilter.builder()
                .q("libci")
                .uid(7L)
                .includeDesc(true)
                .starredBy(3L)
                .includePrivate(false)
                .build();
        var builder = HttpRequestValues.builder();

        assertTrue(resolver.resolve(filter, param(SampleApi.class, GiteaRepoFilter.class), builder));

        var params = requestParamsOf(builder);
        assertEquals("libci", params.getFirst("q"));
        assertEquals("7", params.getFirst("uid"));
        assertEquals("true", params.getFirst("includeDesc"));
        assertEquals("3", params.getFirst("starredBy"));
        assertEquals("false", params.getFirst("private"));
        assertThat(params).doesNotContainKey("topic");
        assertThat(params).doesNotContainKey("includePrivate");
    }

    @Test
    void commitFilterMapsNotPath() {
        var filter = GiteaCommitFilter.builder().sha("abc123").notPath("src/main").build();
        var builder = HttpRequestValues.builder();

        assertTrue(resolver.resolve(filter, param(CommitApi.class, GiteaCommitFilter.class), builder));

        var params = requestParamsOf(builder);
        assertEquals("abc123", params.getFirst("sha"));
        assertEquals("src/main", params.getFirst("not"));
        assertThat(params).doesNotContainKey("notPath");
    }

    @Test
    void pullRequestFilterSendsNonNullFields() {
        var filter = GiteaPullRequestFilter.builder()
                .labels("bug,enhancement")
                .milestone(9L)
                .sort("recentupdate")
                .build();
        var builder = HttpRequestValues.builder();

        assertTrue(resolver.resolve(filter, param(PullRequestApi.class, GiteaPullRequestFilter.class), builder));

        var params = requestParamsOf(builder);
        assertEquals("bug,enhancement", params.getFirst("labels"));
        assertEquals("9", params.getFirst("milestone"));
        assertEquals("recentupdate", params.getFirst("sort"));
        assertThat(params).doesNotContainKey("base_branch");
    }

    @Test
    void userFilterMapsTwoFactorFlag() {
        var filter = GiteaUserFilter.builder()
                .loginName("alice")
                .isAdmin(false)
                .is2FaEnabled(true)
                .build();
        var builder = HttpRequestValues.builder();

        assertTrue(resolver.resolve(filter, param(UserApi.class, GiteaUserFilter.class), builder));

        var params = requestParamsOf(builder);
        assertEquals("alice", params.getFirst("login_name"));
        assertEquals("false", params.getFirst("is_admin"));
        assertEquals("true", params.getFirst("is_2fa_enabled"));
        assertThat(params).doesNotContainKey("is2FaEnabled");
    }

    @Test
    void returnsTrueForNullArgument() {
        var builder = HttpRequestValues.builder();

        assertTrue(resolver.resolve(null, param(SampleApi.class, GiteaRepoFilter.class), builder));
        assertThat(requestParamsOf(builder)).isEmpty();
    }

    @Test
    void returnsFalseForNonAnnotatedParameter() {
        var builder = HttpRequestValues.builder();
        assertFalse(resolver.resolve("not-a-form", nonAnnotatedParam(), builder));
        assertThat(requestParamsOf(builder)).isEmpty();
    }
}
