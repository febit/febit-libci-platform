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

import org.febit.libci.platform.clients.gitlab.model.GitLabUserCreateForm;
import org.febit.libci.platform.clients.gitlab.model.GitLabUserFilter;
import org.febit.libci.platform.clients.gitlab.model.GitLabUserUpdateForm;

import static org.febit.libci.platform.clients.gitlab.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.baseSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitLabAdminUserApiTest {

    private GitLabAdminUserApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GitLabAdminUserApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void search() {
        server.expect(requestTo(BASE_URL + "/api/v4/users?page=1&per_page=10&username=libci-bot"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        [{"id": 7, "username": "libci-bot", "state": "active"}]""", MediaType.APPLICATION_JSON));

        var filter = GitLabUserFilter.builder().username("libci-bot").build();
        IResponse<?> response = api.search(baseSubject(), Pagination.of(1, 10), filter);

        server.verify();
        assertThat(response).isOk().jsonPath().isEqualTo("$.rows[0].username", "libci-bot");
    }

    @Test
    void create() {
        server.expect(requestTo(BASE_URL + "/api/v4/users"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {"id": 8, "username": "libci-bot-2", "state": "active"}""", MediaType.APPLICATION_JSON));

        var body = GitLabUserCreateForm.builder()
                .username("libci-bot-2")
                .name("CI Bot")
                .email("bot@example.com")
                .skipConfirmation(true)
                .build();
        IResponse<?> response = api.create(baseSubject(), body);

        server.verify();
        assertThat(response).isOk().jsonPath().isEqualTo("$.username", "libci-bot-2");
    }

    @Test
    void update() {
        server.expect(requestTo(BASE_URL + "/api/v4/users/8"))
                .andExpect(method(HttpMethod.PUT))
                .andRespond(withSuccess("""
                        {"id": 8, "username": "libci-bot-2", "name": "CI Bot 2"}""", MediaType.APPLICATION_JSON));

        var body = GitLabUserUpdateForm.builder().name("CI Bot 2").build();
        IResponse<?> response = api.update(baseSubject(), 8L, body);

        server.verify();
        assertThat(response).isOk().jsonPath().isEqualTo("$.name", "CI Bot 2");
    }

    @Test
    void deleteWithHardDelete() {
        server.expect(requestTo(BASE_URL + "/api/v4/users/7?hard_delete=true"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        IResponse<Void> response = api.delete(baseSubject(), 7L, true);

        server.verify();
        assertThat(response).isOk();
    }
}
