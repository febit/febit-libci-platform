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
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import org.febit.libci.platform.clients.gitea.model.GiteaCommit;
import org.febit.libci.platform.clients.gitea.model.GiteaCommitFilter;

import static org.febit.libci.platform.clients.gitea.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.repoSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GiteaCommitApiTest {

    private GiteaCommitApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GiteaCommitApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void listOk() {
        var responseHeaders = new HttpHeaders();
        responseHeaders.set("X-Total-Count", "1");
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/commits?page=1&limit=10&sha=main"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                [
                                  {
                                    "sha": "s1",
                                    "html_url": "http://x/c/s1",
                                    "created": "2024-02-01T08:00:00+02:00",
                                    "author": {"login": "octocat", "id": 42},
                                    "commit": {
                                      "message": "msg",
                                      "author": {"name": "a", "email": "a@x", "date": "2024-01-01T10:00:00+05:30"},
                                      "committer": {"name": "c", "email": "c@x", "date": "2024-01-01T10:00:00+05:30"}
                                    }
                                  }
                                ]""",
                        MediaType.APPLICATION_JSON).headers(responseHeaders));

        IResponse<Page<GiteaCommit>> response = api.list(
                repoSubject(), Pagination.of(1, 10), GiteaCommitFilter.builder().sha("main").build());

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.rows[0].sha", "s1")
                .isEqualTo("$.rows[0].htmlUrl", "http://x/c/s1")
                .isEqualTo("$.rows[0].created", "2024-02-01T06:00:00Z")
                .isEqualTo("$.rows[0].author.login", "octocat")
                .isEqualTo("$.rows[0].commit.message", "msg")
                .isEqualTo("$.rows[0].commit.author.name", "a")
                .isEqualTo("$.rows[0].commit.author.date", "2024-01-01T04:30:00Z")
                .isEqualTo("$.rows[0].commit.committer.name", "c");
        assertThat(response).extractingData()
                .satisfies(page -> {
                    assertEquals(1, page.getMeta().getPage());
                    assertEquals(10, page.getMeta().getSize());
                    assertEquals(1, page.getMeta().getTotal());
                });
    }

    @Test
    void filtersByOptions() {
        server.expect(requestTo(BASE_URL
                        + "/api/v1/repos/octocat/hello-world/commits?page=1&limit=10&sha=main&since=2024-01-01T00:00:00Z&files=false&not=legacy"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        IResponse<Page<GiteaCommit>> response = api.list(repoSubject(), Pagination.of(1, 10),
                GiteaCommitFilter.builder()
                        .sha("main")
                        .since("2024-01-01T00:00:00Z")
                        .files(false)
                        .notPath("legacy")
                        .build());

        server.verify();
        assertThat(response).isOk();
    }
}
