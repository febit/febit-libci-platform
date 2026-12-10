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

import org.febit.libci.platform.clients.gitlab.model.GitLabTag;
import org.febit.libci.platform.clients.gitlab.model.GitLabTagCreateForm;

import static org.febit.libci.platform.clients.gitlab.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.ENCODED_PROJECT;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.projectSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitLabTagApiTest {

    private GitLabTagApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GitLabTagApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void list() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT
                        + "/repository/tags?page=1&per_page=10"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        [{"name": "v1.0.0", "commit": {"id": "abc123"}}]""", MediaType.APPLICATION_JSON));

        IResponse<Page<GitLabTag>> response = api.list(projectSubject(), Pagination.of(1, 10));

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.rows[0].name", "v1.0.0")
                .isEqualTo("$.rows[0].commit.id", "abc123");
    }

    @Test
    void getEncodesSlashInTagName() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT
                        + "/repository/tags/release%2Fv1"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"name": "release/v1", "commit": {"id": "c0ffee"}}""", MediaType.APPLICATION_JSON));

        IResponse<GitLabTag> response = api.get(projectSubject(), "release/v1");

        server.verify();
        assertThat(response).isOk().jsonPath().isEqualTo("$.name", "release/v1");
    }

    @Test
    void create() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT + "/repository/tags"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {"name": "v2.0.0", "commit": {"id": "deadbeef"}}""", MediaType.APPLICATION_JSON));

        var body = GitLabTagCreateForm.builder().tagName("v2.0.0").ref("main").build();
        IResponse<GitLabTag> response = api.create(projectSubject(), body);

        server.verify();
        assertThat(response).isOk().jsonPath().isEqualTo("$.name", "v2.0.0");
    }

    @Test
    void delete() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT
                        + "/repository/tags/v1.0.0"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        IResponse<Void> response = api.delete(projectSubject(), "v1.0.0");

        server.verify();
        assertThat(response).isOk();
    }
}
