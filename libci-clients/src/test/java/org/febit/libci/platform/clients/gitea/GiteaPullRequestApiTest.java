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

import org.febit.libci.platform.clients.gitea.model.GiteaPullRequest;
import org.febit.libci.platform.clients.gitea.model.GiteaPullRequestFilter;

import static org.febit.libci.platform.clients.gitea.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.repoSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GiteaPullRequestApiTest {

    private GiteaPullRequestApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GiteaPullRequestApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void list() {
        var responseHeaders = new HttpHeaders();
        responseHeaders.set("X-Total-Count", "2");
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/pulls?page=1&limit=10&state=open"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                [
                                  {
                                    "number": 42,
                                    "title": "Add CI config",
                                    "body": "please review",
                                    "state": "open",
                                    "html_url": "http://gitea.example.com/octocat/hello-world/pulls/42",
                                    "draft": false,
                                    "mergeable": true,
                                    "merged": false,
                                    "head": {"label": "octocat:feature/ci", "ref": "feature/ci", "sha": "abc123", "repo_id": 7},
                                    "base": {"label": "octocat:main", "ref": "main", "sha": "def456", "repo_id": 7},
                                    "user": {"login": "octocat", "id": 1, "full_name": "The Octocat"},
                                    "assignees": [{"login": "alice", "id": 2}]
                                  },
                                  {
                                    "number": 43,
                                    "title": "Fix build",
                                    "state": "closed",
                                    "merged": true,
                                    "head": {"ref": "fix/build", "sha": "ghi789"},
                                    "base": {"ref": "main", "sha": "def456"},
                                    "user": {"login": "bob", "id": 3}
                                  }
                                ]""",
                        MediaType.APPLICATION_JSON).headers(responseHeaders));

        IResponse<Page<GiteaPullRequest>> response = api.list(
                repoSubject(), Pagination.of(1, 10), GiteaPullRequestFilter.builder().build(), "open");

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.rows[0].number", 42)
                .isEqualTo("$.rows[0].state", "open")
                .isEqualTo("$.rows[0].head.ref", "feature/ci")
                .isEqualTo("$.rows[0].base.ref", "main")
                .isEqualTo("$.rows[0].user.login", "octocat")
                .isEqualTo("$.rows[1].state", "closed")
                .isEqualTo("$.rows[1].merged", true);
        assertThat(response).extractingData()
                .satisfies(page -> {
                    assertEquals(1, page.getMeta().getPage());
                    assertEquals(10, page.getMeta().getSize());
                    assertEquals(2, page.getMeta().getTotal());
                });
    }

    @Test
    void filtersByOptions() {
        server.expect(requestTo(BASE_URL
                        + "/api/v1/repos/octocat/hello-world/pulls?page=1&limit=10&base_branch=main&labels=5&sort=priority&state=open"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        IResponse<Page<GiteaPullRequest>> response = api.list(
                repoSubject(),
                Pagination.of(1, 10),
                GiteaPullRequestFilter.builder()
                        .baseBranch("main")
                        .labels("5")
                        .sort("priority")
                        .build(),
                "open");

        server.verify();
        assertThat(response).isOk();
    }

    @Test
    void get() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/pulls/42"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                {
                                  "number": 42,
                                  "title": "Add CI config",
                                  "state": "open",
                                  "merged": false,
                                  "merge_commit_sha": "merge001",
                                  "head": {"ref": "feature/ci", "sha": "abc123"},
                                  "base": {"ref": "main", "sha": "def456"},
                                  "user": {"login": "octocat"},
                                  "changed_files": 3,
                                  "additions": 10,
                                  "deletions": 2,
                                  "commits": 1
                                }""",
                        MediaType.APPLICATION_JSON));

        IResponse<GiteaPullRequest> response = api.get(repoSubject(), 42L);

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.number", 42)
                .isEqualTo("$.state", "open")
                .isEqualTo("$.merged", false)
                .isEqualTo("$.head.sha", "abc123")
                .isEqualTo("$.base.ref", "main")
                .isEqualTo("$.user.login", "octocat")
                .isEqualTo("$.changedFiles", 3);
    }
}
