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

import org.febit.libci.platform.clients.gitlab.model.GitLabCommitStatusState;
import org.febit.libci.platform.clients.gitlab.model.GitLabStatusCreateForm;

import static org.febit.libci.platform.clients.gitlab.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.ENCODED_PROJECT;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.projectSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitLabCommitStatusApiTest {

    private GitLabCommitStatusApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GitLabCommitStatusApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void create() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT + "/statuses/abc123"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {"id": 9, "sha": "abc123", "status": "success", "name": "libci"}""",
                        MediaType.APPLICATION_JSON));

        var body = GitLabStatusCreateForm.builder()
                .state(GitLabCommitStatusState.SUCCESS)
                .name("libci")
                .build();
        IResponse<?> response = api.create(projectSubject(), "abc123", body);

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.status", "success")
                .isEqualTo("$.name", "libci");
    }

    @Test
    void listStatuses() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT
                        + "/repository/commits/abc123/statuses?page=1&per_page=20"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        [{"id": 9, "status": "success", "name": "libci"}]""", MediaType.APPLICATION_JSON));

        var response = api.list(projectSubject(), "abc123", Pagination.of(1, 20));

        server.verify();
        assertThat(response).isOk().jsonPath().isEqualTo("$.rows[0].status", "success");
    }
}
