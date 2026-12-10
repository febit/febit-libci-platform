/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import org.febit.libci.platform.clients.gitea.model.GiteaUser;

import static org.febit.libci.platform.clients.gitea.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.baseSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GiteaUserApiTest {

    private GiteaUserApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GiteaUserApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void get() {
        server.expect(requestTo(BASE_URL + "/api/v1/user"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                {
                                  "id": 42,
                                  "login": "octocat",
                                  "full_name": "The Octocat",
                                  "email": "octocat@gitea.org",
                                  "avatar_url": "http://gitea.example.com/avatars/42",
                                  "html_url": "http://gitea.example.com/octocat",
                                  "is_admin": false,
                                  "active": true,
                                  "visibility": "public",
                                  "language": "en-US",
                                  "website": "https://example.com",
                                  "description": "ci bot"
                                }""",
                        MediaType.APPLICATION_JSON));

        IResponse<GiteaUser> response = api.get(baseSubject());

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.id", 42)
                .isEqualTo("$.login", "octocat")
                .isEqualTo("$.fullName", "The Octocat")
                .isEqualTo("$.email", "octocat@gitea.org")
                .isEqualTo("$.isAdmin", false)
                .isEqualTo("$.active", true)
                .isEqualTo("$.visibility", "public");
    }
}
