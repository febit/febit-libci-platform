/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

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

import org.febit.libci.platform.clients.gitlab.model.GitLabBranch;

import static org.febit.libci.platform.clients.gitlab.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.ENCODED_PROJECT;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.projectSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitLabBranchApiTest {

    private GitLabBranchApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GitLabBranchApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Nested
    class List {

        @Test
        void ok() {
            var responseHeaders = new HttpHeaders();
            responseHeaders.set("X-Total", "1");
            server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT
                            + "/repository/branches?page=1&per_page=10"))
                    .andExpect(method(HttpMethod.GET))
                    .andExpect(header("PRIVATE-TOKEN", "secret"))
                    .andRespond(withSuccess("""
                                    [
                                      {
                                        "name": "main",
                                        "default": true,
                                        "protected": false,
                                        "commit": {"id": "abc123", "message": "init"}
                                      }
                                    ]""",
                            MediaType.APPLICATION_JSON).headers(responseHeaders));

            IResponse<Page<GitLabBranch>> response = api.list(projectSubject(), Pagination.of(1, 10), null);

            server.verify();
            assertThat(response).isOk()
                    .jsonPath()
                    .isEqualTo("$.rows[0].name", "main")
                    .isEqualTo("$.rows[0].default", true)
                    .isEqualTo("$.rows[0].commit.id", "abc123");
            assertEquals(1, response.getData().getMeta().getTotal());
        }

        @Test
        void filtersByKeywordAndSorts() {
            server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT
                            + "/repository/branches?page=2&per_page=20&order_by=name&sort=asc&search=feat"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

            var pagination = Pagination.builder(2, 20).asc("name").build();
            IResponse<Page<GitLabBranch>> response = api.list(projectSubject(), pagination, "feat");

            server.verify();
            assertThat(response).isOk();
        }
    }

    @Nested
    class Get {

        @Test
        void encodesSlashInBranchName() {
            server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT
                            + "/repository/branches/feature%2Ffoo"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withSuccess("""
                                    {"name": "feature/foo", "commit": {"id": "deadbeef"}}""",
                            MediaType.APPLICATION_JSON));

            IResponse<GitLabBranch> response = api.get(projectSubject(), "feature/foo");

            server.verify();
            assertThat(response).isOk()
                    .jsonPath()
                    .isEqualTo("$.name", "feature/foo")
                    .isEqualTo("$.commit.id", "deadbeef");
        }

        @Test
        void rejectsPathTraversal() {
            assertThrows(IllegalArgumentException.class, () -> api.get(projectSubject(), "../secret"));
        }

        @Test
        void decodesObjectShapedErrorMessage() {
            server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT
                            + "/repository/branches/ghost"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withStatus(HttpStatus.NOT_FOUND)
                            .contentType(MediaType.APPLICATION_JSON)
                            .body("""
                                    {"message": {"branch": ["is invalid", "does not exist"]}}"""));

            IResponse<GitLabBranch> response = api.get(projectSubject(), "ghost");

            server.verify();
            assertThat(response).isFailedWithStatus(404)
                    .hasMessage("branch: is invalid, does not exist");
        }
    }
}
