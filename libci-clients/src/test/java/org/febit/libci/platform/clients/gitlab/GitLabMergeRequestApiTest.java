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

import org.febit.libci.platform.clients.gitlab.model.GitLabMergeRequestFilter;

import static org.febit.libci.platform.clients.gitlab.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.ENCODED_PROJECT;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.projectSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitLabMergeRequestApiTest {

    private GitLabMergeRequestApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GitLabMergeRequestApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void list() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT
                        + "/merge_requests?page=1&per_page=10&state=opened"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        [{"id": 1, "iid": 3, "title": "feat", "state": "opened", "source_branch": "dev", "target_branch": "main"}]""",
                        MediaType.APPLICATION_JSON));

        var filter = GitLabMergeRequestFilter.builder().state("opened").build();
        var response = api.list(projectSubject(), Pagination.of(1, 10), filter);

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.rows[0].iid", 3)
                .isEqualTo("$.rows[0].state", "opened")
                .isEqualTo("$.rows[0].sourceBranch", "dev");
    }

    @Test
    void get() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT + "/merge_requests/3"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id": 1, "iid": 3, "sha": "abc123", "state": "merged"}""", MediaType.APPLICATION_JSON));

        IResponse<?> response = api.get(projectSubject(), 3L);

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.sha", "abc123")
                .isEqualTo("$.state", "merged");
    }
}
