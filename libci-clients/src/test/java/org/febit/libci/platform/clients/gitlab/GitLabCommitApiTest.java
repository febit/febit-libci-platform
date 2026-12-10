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
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import org.febit.libci.platform.clients.gitlab.model.GitLabCommit;
import org.febit.libci.platform.clients.gitlab.model.GitLabCommitFilter;

import static org.febit.libci.platform.clients.gitlab.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.ENCODED_PROJECT;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.projectSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitLabCommitApiTest {

    private GitLabCommitApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GitLabCommitApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void listMapsGitLabQueryNames() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT
                        + "/repository/commits?page=1&per_page=10&ref_name=main&since=2024-01-01T00:00:00Z&with_stats=true"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        [
                          {
                            "id": "abc123",
                            "short_id": "abc",
                            "title": "init",
                            "author_name": "cat",
                            "created_at": "2024-01-01T12:00:00Z",
                            "stats": {"additions": 2, "deletions": 1, "total": 3}
                          }
                        ]""", MediaType.APPLICATION_JSON));

        var filter = GitLabCommitFilter.builder()
                .refName("main")
                .since("2024-01-01T00:00:00Z")
                .withStats(true)
                .build();
        IResponse<Page<GitLabCommit>> response = api.list(projectSubject(), Pagination.of(1, 10), filter);

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.rows[0].id", "abc123")
                .isEqualTo("$.rows[0].shortId", "abc")
                .isEqualTo("$.rows[0].authorName", "cat")
                .isEqualTo("$.rows[0].stats.total", 3)
                .isEqualTo("$.rows[0].createdAt", "2024-01-01T12:00:00Z");
    }
}
