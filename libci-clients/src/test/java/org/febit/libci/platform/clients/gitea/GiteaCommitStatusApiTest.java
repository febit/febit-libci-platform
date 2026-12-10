/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import org.febit.libci.platform.clients.gitea.model.GiteaCombinedStatus;
import org.febit.libci.platform.clients.gitea.model.GiteaCommitStatus;
import org.febit.libci.platform.clients.gitea.model.GiteaCommitStatusState;
import org.febit.libci.platform.clients.gitea.model.GiteaStatusCreateForm;

import static org.febit.libci.platform.clients.gitea.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.repoSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GiteaCommitStatusApiTest {

    private GiteaCommitStatusApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GiteaCommitStatusApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void create() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/statuses/abc123"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                                {
                                  "id": 99,
                                  "context": "ci/build",
                                  "description": "build ok",
                                  "status": "success",
                                  "target_url": "http://ci.example.com/runs/1",
                                  "url": "http://gitea.example.com/repos/octocat/hello-world/statuses/99",
                                  "created_at": "2024-03-01T10:00:00+02:00",
                                  "updated_at": "2024-03-01T10:00:00+02:00"
                                }""",
                        MediaType.APPLICATION_JSON));

        IResponse<GiteaCommitStatus> response = api.create(repoSubject(), "abc123",
                GiteaStatusCreateForm.builder()
                        .state(GiteaCommitStatusState.SUCCESS)
                        .targetUrl("http://ci.example.com/runs/1")
                        .description("build ok")
                        .context("ci/build")
                        .build());

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.id", 99)
                .isEqualTo("$.context", "ci/build")
                .isEqualTo("$.status", "success")
                .isEqualTo("$.targetUrl", "http://ci.example.com/runs/1");
    }

    @Test
    void getCombined() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/commits/main/status?page=1&limit=10"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                {
                                  "sha": "abc123",
                                  "state": "success",
                                  "total_count": 2,
                                  "commit_url": "http://gitea.example.com/repos/octocat/hello-world/commits/abc123",
                                  "url": "http://gitea.example.com/repos/octocat/hello-world/commits/main/status",
                                  "statuses": [
                                    {
                                      "id": 98,
                                      "context": "ci/lint",
                                      "status": "success",
                                      "target_url": "http://ci.example.com/runs/1"
                                    },
                                    {
                                      "id": 99,
                                      "context": "ci/build",
                                      "status": "failure",
                                      "target_url": "http://ci.example.com/runs/2"
                                    }
                                  ]
                                }""",
                        MediaType.APPLICATION_JSON));

        IResponse<GiteaCombinedStatus> response = api.getCombined(repoSubject(), "main", Pagination.of(1, 10));

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.sha", "abc123")
                .isEqualTo("$.state", "success")
                .isEqualTo("$.totalCount", 2)
                .isEqualTo("$.statuses[0].context", "ci/lint")
                .isEqualTo("$.statuses[0].status", "success")
                .isEqualTo("$.statuses[1].status", "failure");
    }
}
