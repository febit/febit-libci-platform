/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import org.febit.libci.platform.clients.gitea.model.GiteaRepoFilter;
import org.febit.libci.platform.clients.gitea.model.GiteaRepository;
import org.febit.libci.platform.clients.gitea.model.GiteaRepositorySearchResult;

import static org.febit.libci.platform.clients.gitea.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.TOKEN;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.baseSubject;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.repoSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GiteaRepoApiTest {

    private GiteaRepoApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GiteaRepoApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Nested
    class Get {

        @Test
        void ok() {
            server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world"))
                    .andExpect(method(HttpMethod.GET))
                    .andExpect(header(HttpHeaders.AUTHORIZATION, "token " + TOKEN))
                    .andRespond(withSuccess(
                            "{\"id\":123,\"name\":\"hello-world\",\"full_name\":\"octocat/hello-world\","
                                    + "\"private\":true,\"default_branch\":\"main\","
                                    + "\"owner\":{\"id\":42,\"login\":\"octocat\"},"
                                    + "\"html_url\":\"https://gitea.example.com/octocat/hello-world\"}",
                            MediaType.APPLICATION_JSON));

            IResponse<GiteaRepository> response = api.get(repoSubject());

            server.verify();
            assertThat(response).isOk()
                    .jsonPath()
                    .isEqualTo("$.id", 123)
                    .isEqualTo("$.fullName", "octocat/hello-world")
                    .isEqualTo("$.defaultBranch", "main")
                    .isEqualTo("$.private", true)
                    .isEqualTo("$.owner.login", "octocat");
        }

        @Test
        void withoutToken() {
            server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

            IResponse<GiteaRepository> response = api.get(repoSubject(null));

            server.verify();
            assertThat(response).isOk();
        }

        @Test
        void x404() {
            server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withStatus(HttpStatus.NOT_FOUND)
                            .body("{\"message\":\"repo not found\"}")
                            .contentType(MediaType.APPLICATION_JSON));

            IResponse<GiteaRepository> response = api.get(repoSubject());

            server.verify();
            assertThat(response).isFailed().hasStatus(404).hasMessage("repo not found");
        }

        @Nested
        class Search {

            @Test
            void ok() {
                var responseHeaders = new HttpHeaders();
                responseHeaders.set(GiteaClient.HEADER_TOTAL_COUNT, "42");
                server.expect(requestTo(BASE_URL + "/api/v1/repos/search?page=1&limit=10&q=libci&uid=7"))
                        .andExpect(method(HttpMethod.GET))
                        .andRespond(withSuccess("""
                                        {
                                          "data": [
                                            {
                                              "id": 101,
                                              "name": "libci",
                                              "full_name": "octocat/libci",
                                              "description": "CI platform",
                                              "private": false,
                                              "default_branch": "main",
                                              "html_url": "https://gitea.example.com/octocat/libci"
                                            },
                                            {
                                              "id": 102,
                                              "name": "libci-docs",
                                              "full_name": "octocat/libci-docs",
                                              "private": true,
                                              "default_branch": "main"
                                            }
                                          ],
                                          "ok": true
                                        }""",
                                MediaType.APPLICATION_JSON)
                                .headers(responseHeaders));

                IResponse<GiteaRepositorySearchResult> response = api.search(
                        baseSubject(), Pagination.of(1, 10), GiteaRepoFilter.builder().q("libci").uid(7L).build());

                server.verify();
                assertThat(response).isOk()
                        .jsonPath()
                        .isEqualTo("$.data[0].fullName", "octocat/libci")
                        .isEqualTo("$.data[0].name", "libci")
                        .isEqualTo("$.data[1].name", "libci-docs");
                assertThat(response).extractingData().satisfies(data -> assertEquals(42L, data.count()));
            }

            @Test
            void countIsNullWithoutTotalHeader() {
                server.expect(requestTo(BASE_URL + "/api/v1/repos/search?page=2&limit=5&q=none"))
                        .andExpect(method(HttpMethod.GET))
                        .andRespond(withSuccess("{\"data\":[],\"ok\":true}", MediaType.APPLICATION_JSON));

                IResponse<GiteaRepositorySearchResult> response = api.search(
                        baseSubject(), Pagination.of(2, 5), GiteaRepoFilter.builder().q("none").build());

                server.verify();
                assertThat(response).extractingData().satisfies(data -> assertNull(data.count()));
            }
        }
    }
}
