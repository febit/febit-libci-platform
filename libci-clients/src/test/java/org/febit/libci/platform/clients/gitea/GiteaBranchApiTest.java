/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import org.febit.libci.platform.clients.gitea.model.GiteaBranch;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.febit.libci.platform.clients.gitea.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.repoSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GiteaBranchApiTest {

    private GiteaBranchApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GiteaBranchApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Nested
    class List {

        @Test
        void ok() {
            var responseHeaders = new HttpHeaders();
            responseHeaders.set("X-Total-Count", "1");
            server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/branches?page=1&limit=10"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withSuccess("""
                                    [
                                      {
                                        "name": "main",
                                        "protected": true,
                                        "commit": {
                                          "id": "abc123",
                                          "message": "init",
                                          "timestamp": "2024-01-01T12:00:00+02:00",
                                          "author": {"name": "a", "email": "a@x"}
                                        }
                                      }
                                    ]""",
                            MediaType.APPLICATION_JSON).headers(responseHeaders));

            IResponse<Page<GiteaBranch>> response = api.list(repoSubject(), Pagination.of(1, 10), null);

            server.verify();
            assertThat(response).isOk()
                    .jsonPath()
                    .isEqualTo("$.rows[0].name", "main")
                    .isEqualTo("$.rows[0].protected", true)
                    .isEqualTo("$.rows[0].commit.id", "abc123")
                    .isEqualTo("$.rows[0].commit.author.name", "a")
                    .isEqualTo("$.rows[0].commit.timestamp", "2024-01-01T10:00:00Z");
            assertThat(response).extractingData()
                    .satisfies(page -> {
                        assertEquals(1, page.getMeta().getPage());
                        assertEquals(10, page.getMeta().getSize());
                        assertEquals(1, page.getMeta().getTotal());
                    });
        }

        @Test
        void filtersByKeyword() {
            server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/branches?page=1&limit=10&q=feat"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

            IResponse<Page<GiteaBranch>> response = api.list(repoSubject(), Pagination.of(1, 10), "feat");

            server.verify();
            assertThat(response).isOk();
        }

        @Test
        void serverErrorUnknownMessage() {
            server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/branches?page=1&limit=10"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

            IResponse<Page<GiteaBranch>> response = api.list(repoSubject(), Pagination.of(1, 10), null);

            server.verify();
            assertThat(response).isFailedWithStatus(500).hasMessage("Failed with unknown error");
        }
    }

    @Nested
    class Get {

        @Test
        void ok() {
            server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/branches/main"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withSuccess("""
                                    {
                                      "name": "main",
                                      "protected": false,
                                      "commit": {"id": "abc123", "message": "init"}
                                    }""",
                            MediaType.APPLICATION_JSON));

            IResponse<GiteaBranch> response = api.get(repoSubject(), "main");

            server.verify();
            assertThat(response).isOk()
                    .jsonPath()
                    .isEqualTo("$.name", "main")
                    .isEqualTo("$.protected", false)
                    .isEqualTo("$.commit.id", "abc123");
        }

        @Test
        void preservesSlashInBranchName() {
            server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/branches/feature/foo"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withSuccess("""
                                    {
                                      "name": "feature/foo",
                                      "protected": false,
                                      "commit": {"id": "deadbeef", "message": "feat"}
                                    }""",
                            MediaType.APPLICATION_JSON));

            IResponse<GiteaBranch> response = api.get(repoSubject(), "feature/foo");

            server.verify();
            assertThat(response).isOk()
                    .jsonPath()
                    .isEqualTo("$.name", "feature/foo")
                    .isEqualTo("$.commit.id", "deadbeef");
        }

        @Test
        void preservesMultiSegmentSlashInBranchName() {
            server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/branches/feature/sub/foo"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withSuccess("""
                                    {
                                      "name": "feature/sub/foo",
                                      "protected": false,
                                      "commit": {"id": "c0ffee", "message": "feat sub"}
                                    }""",
                            MediaType.APPLICATION_JSON));

            IResponse<GiteaBranch> response = api.get(repoSubject(), "feature/sub/foo");

            server.verify();
            assertThat(response).isOk()
                    .jsonPath()
                    .isEqualTo("$.name", "feature/sub/foo")
                    .isEqualTo("$.commit.id", "c0ffee");
        }

        @Test
        void rejectsPathTraversalInBranchName() {
            // Traversal must fail before any request is sent.
            assertThatThrownBy(() -> api.get(repoSubject(), "../secret"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("SubPath must not escape");
        }

        @Test
        void getNotFoundWithErrorMessage() {
            server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/branches/ghost"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                            .body("{\"message\": \"Branch not found\"}"));

            IResponse<GiteaBranch> response = api.get(repoSubject(), "ghost");

            server.verify();
            assertThat(response).isFailedWithStatus(404).hasMessage("Branch not found");
        }

        @Test
        void getServerErrorUnknownMessage() {
            server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/branches/main"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

            IResponse<GiteaBranch> response = api.get(repoSubject(), "main");

            server.verify();
            assertThat(response).isFailedWithStatus(500).hasMessage("Failed with unknown error");
        }
    }
}
