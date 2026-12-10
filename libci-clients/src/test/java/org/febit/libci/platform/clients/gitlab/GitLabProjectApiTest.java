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

import org.febit.libci.platform.clients.gitlab.model.GitLabMemberCreateForm;
import org.febit.libci.platform.clients.gitlab.model.GitLabProject;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectFilter;
import org.febit.libci.platform.clients.gitlab.model.GitLabVisibility;

import static org.febit.libci.platform.clients.gitlab.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.ENCODED_PROJECT;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.baseSubject;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.projectSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitLabProjectApiTest {

    private GitLabProjectApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GitLabProjectApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void getWithEncodedProjectPath() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {
                          "id": 42,
                          "path_with_namespace": "octocat/hello-world",
                          "default_branch": "main",
                          "visibility": "private",
                          "namespace": {"full_path": "octocat", "kind": "user"}
                        }""", MediaType.APPLICATION_JSON));

        IResponse<GitLabProject> response = api.get(projectSubject());

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.id", 42)
                .isEqualTo("$.pathWithNamespace", "octocat/hello-world")
                .isEqualTo("$.defaultBranch", "main")
                .isEqualTo("$.visibility", "private")
                .isEqualTo("$.namespace.fullPath", "octocat")
                .isEqualTo("$.namespace.kind", "user");
    }

    @Test
    void search() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects?page=1&per_page=10&search=libci&visibility=private"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        IResponse<?> response = api.search(
                baseSubject(), Pagination.of(1, 10), GitLabProjectFilter.builder()
                        .search("libci")
                        .visibility(GitLabVisibility.PRIVATE)
                        .build()
        );

        server.verify();
        assertThat(response).isOk();
    }

    @Test
    void addMember() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT + "/members"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {"id": 7, "username": "libci-bot", "access_level": 30}""", MediaType.APPLICATION_JSON));

        var body = GitLabMemberCreateForm.builder().userId(7L).accessLevel(30).build();
        IResponse<?> response = api.addMember(projectSubject(), body);

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.username", "libci-bot")
                .isEqualTo("$.accessLevel", 30);
    }

    @Test
    void removeMember() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT + "/members/7"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        IResponse<Void> response = api.removeMember(projectSubject(), 7L);

        server.verify();
        assertThat(response).isOk();
    }
}
