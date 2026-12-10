/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.febit.lang.Tuple2;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import org.febit.libci.platform.clients.gitlab.model.GitLabBaseSubject;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectSubject;
import org.febit.libci.platform.common.security.SecretString;

import static org.febit.libci.platform.clients.gitlab.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.BASE_URL;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitLabTokenTypeTest {

    private GitLabUserApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        Tuple2<GitLabUserApi, MockRestServiceServer> mocked = mockApi(GitLabUserApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void jobTokenUsesJobTokenHeader() {
        server.expect(requestTo(BASE_URL + "/api/v4/user"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("JOB-TOKEN", "job-secret"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        var subject = GitLabBaseSubject.builder()
                .baseUrl(BASE_URL)
                .jobToken(SecretString.of("job-secret"))
                .build();
        api.get(subject);

        server.verify();
    }

    @Test
    void bearerTokenUsesAuthorizationHeader() {
        server.expect(requestTo(BASE_URL + "/api/v4/user"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer oauth-secret"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        var subject = GitLabBaseSubject.builder()
                .baseUrl(BASE_URL)
                .bearerToken(SecretString.of("oauth-secret"))
                .build();
        api.get(subject);

        server.verify();
    }

    @Test
    void numericProjectIsNotEncoded() {
        var subject = GitLabProjectSubject.builder()
                .baseUrl(BASE_URL)
                .privateToken(SecretString.of("secret"))
                .project("42")
                .build();

        var serverForProject = mockApi(GitLabBranchApi.class);
        serverForProject.v2().expect(requestTo(BASE_URL + "/api/v4/projects/42/repository/branches/main"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        serverForProject.v1().get(subject, "main");

        serverForProject.v2().verify();
    }
}
