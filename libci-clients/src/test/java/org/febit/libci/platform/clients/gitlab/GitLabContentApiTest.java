/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import org.febit.libci.platform.clients.gitlab.model.GitLabRepositoryFile;

import static org.febit.libci.platform.clients.gitlab.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.ENCODED_PROJECT;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.projectSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitLabContentApiTest {

    private GitLabContentApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GitLabContentApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void getEncodesFilePath() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT
                        + "/repository/files/app%2Fmodels%2Fkey.rb?ref=main"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {
                          "file_name": "key.rb",
                          "file_path": "app/models/key.rb",
                          "content": "IyBzY2hlbWE=",
                          "encoding": "base64",
                          "blob_id": "blob1",
                          "commit_id": "commit1"
                        }""", MediaType.APPLICATION_JSON));

        IResponse<GitLabRepositoryFile> response = api.get(projectSubject(), "app/models/key.rb", "main");

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.fileName", "key.rb")
                .isEqualTo("$.filePath", "app/models/key.rb")
                .isEqualTo("$.encoding", "base64")
                .isEqualTo("$.blobId", "blob1")
                .isEqualTo("$.commitId", "commit1");
    }
}
