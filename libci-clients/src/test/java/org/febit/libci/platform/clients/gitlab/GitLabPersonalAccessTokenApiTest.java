/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import org.febit.libci.platform.clients.gitlab.model.GitLabPersonalAccessToken;
import org.febit.libci.platform.clients.gitlab.model.GitLabPersonalAccessTokenCreateForm;

import java.time.Instant;
import java.util.List;

import static org.febit.libci.platform.clients.gitlab.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.baseSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitLabPersonalAccessTokenApiTest {

    private GitLabPersonalAccessTokenApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GitLabPersonalAccessTokenApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void list() {
        server.expect(requestTo(BASE_URL + "/api/v4/personal_access_tokens?page=1&per_page=10"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        [{"id": 11, "name": "libci", "scopes": ["api", "read_repository"]}]""",
                        MediaType.APPLICATION_JSON));

        IResponse<?> response = api.list(baseSubject(), Pagination.of(1, 10));

        server.verify();
        assertThat(response).isOk().jsonPath().isEqualTo("$.rows[0].id", 11);
    }

    @Test
    void create() {
        server.expect(requestTo(BASE_URL + "/api/v4/users/7/personal_access_tokens"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {"id": 11, "name": "libci", "token": "pat-secret", "created_at": "2024-01-01T00:00:00Z", "scopes": ["api"]}""",
                        MediaType.APPLICATION_JSON));

        var body = GitLabPersonalAccessTokenCreateForm.builder()
                .name("libci")
                .scopes(List.of("api"))
                .build();
        var response = api.create(baseSubject(), 7L, body);

        server.verify();
        assertThat(response).isOk();
        assertThat(response).extracting(GitLabPersonalAccessToken::name).isEqualTo("libci");
        assertThat(response).extracting(token -> token.token().reveal()).isEqualTo("pat-secret");
        assertThat(response).extracting(GitLabPersonalAccessToken::createdAt)
                .isEqualTo(Instant.parse("2024-01-01T00:00:00Z"));
    }

    @Test
    void delete() {
        server.expect(requestTo(BASE_URL + "/api/v4/personal_access_tokens/11"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        IResponse<Void> response = api.delete(baseSubject(), 11L);

        server.verify();
        assertThat(response).isOk();
    }
}
