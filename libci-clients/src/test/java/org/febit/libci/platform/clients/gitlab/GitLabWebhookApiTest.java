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

import org.febit.libci.platform.clients.gitlab.model.GitLabHookForm;

import static org.febit.libci.platform.clients.gitlab.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.ENCODED_PROJECT;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.projectSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitLabWebhookApiTest {

    private GitLabWebhookApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GitLabWebhookApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void list() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT
                        + "/hooks?page=1&per_page=10"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        [{"id": 5, "url": "https://libci.example.com/hooks", "push_events": true}]""",
                        MediaType.APPLICATION_JSON));

        IResponse<?> response = api.list(projectSubject(), Pagination.of(1, 10));

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.rows[0].id", 5)
                .isEqualTo("$.rows[0].pushEvents", true);
    }

    @Test
    void create() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT + "/hooks"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(containsString("\"name\":\"libci-auto\"")))
                .andRespond(withSuccess("""
                        {"id": 6, "name": "libci-auto", "url": "https://libci.example.com/hooks", "push_events": true}""",
                        MediaType.APPLICATION_JSON));

        var body = GitLabHookForm.builder()
                .url("https://libci.example.com/hooks")
                .name("libci-auto")
                .pushEvents(true)
                .build();
        IResponse<?> response = api.create(projectSubject(), body);

        server.verify();
        assertThat(response).isOk().jsonPath().isEqualTo("$.id", 6);
    }

    @Test
    void get() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT + "/hooks/5"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id": 5, "url": "https://libci.example.com/hooks"}""", MediaType.APPLICATION_JSON));

        IResponse<?> response = api.get(projectSubject(), 5L);

        server.verify();
        assertThat(response).isOk().jsonPath().isEqualTo("$.url", "https://libci.example.com/hooks");
    }

    @Test
    void updateUsesPut() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT + "/hooks/5"))
                .andExpect(method(HttpMethod.PUT))
                .andRespond(withSuccess("""
                        {"id": 5, "url": "https://libci.example.com/hooks", "push_events": true}""",
                        MediaType.APPLICATION_JSON));

        var body = GitLabHookForm.builder()
                .url("https://libci.example.com/hooks")
                .pushEvents(true)
                .mergeRequestsEvents(true)
                .build();
        IResponse<?> response = api.update(projectSubject(), 5L, body);

        server.verify();
        assertThat(response).isOk().jsonPath().isEqualTo("$.id", 5);
    }

    @Test
    void delete() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT + "/hooks/5"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        IResponse<Void> response = api.delete(projectSubject(), 5L);

        server.verify();
        assertThat(response).isOk();
    }
}
