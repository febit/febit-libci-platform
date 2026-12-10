/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import org.febit.libci.platform.clients.gitlab.model.GitLabUser;

import static org.febit.libci.platform.clients.gitlab.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.baseSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitLabUserApiTest {

    private GitLabUserApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GitLabUserApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void get() {
        server.expect(requestTo(BASE_URL + "/api/v4/user"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id": 7, "username": "libci-bot", "name": "CI Bot", "state": "active"}""",
                        MediaType.APPLICATION_JSON));

        IResponse<GitLabUser> response = api.get(baseSubject());

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.username", "libci-bot")
                .isEqualTo("$.name", "CI Bot")
                .isEqualTo("$.state", "active");
    }

    @Test
    void getById() {
        server.expect(requestTo(BASE_URL + "/api/v4/users/42"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id": 42, "username": "project_7_bot_ci", "bot": true}""",
                        MediaType.APPLICATION_JSON));

        IResponse<GitLabUser> response = api.getById(baseSubject(), 42L);

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.id", 42)
                .isEqualTo("$.username", "project_7_bot_ci")
                .isEqualTo("$.bot", true);
    }
}
