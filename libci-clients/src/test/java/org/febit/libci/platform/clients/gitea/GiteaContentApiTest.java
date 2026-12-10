/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.clients.gitea.model.GiteaContent;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.febit.libci.platform.clients.gitea.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.repoSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GiteaContentApiTest {

    private GiteaContentApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GiteaContentApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void get() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/contents/.libci/ci.yml?ref=main"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                {
                                  "name": "ci.yml",
                                  "path": ".libci/ci.yml",
                                  "sha": "filesha",
                                  "type": "file",
                                  "encoding": "base64",
                                  "content": "bmFtZTogaVxu",
                                  "size": 11,
                                  "download_url": "http://gitea.example.com/repos/octocat/hello-world/raw/.libci/ci.yml",
                                  "html_url": "http://gitea.example.com/octocat/hello-world/src/branch/main/.libci/ci.yml",
                                  "target": "",
                                  "mode": "100644",
                                  "last_commit_sha": "commitsha",
                                  "last_commit_message": "add ci",
                                  "last_author_date": "2024-03-01T10:00:00Z",
                                  "last_committer_date": "2024-03-01T10:00:00Z"
                                }""",
                        MediaType.APPLICATION_JSON));

        IResponse<GiteaContent> response = api.get(repoSubject(), ".libci/ci.yml", "main");

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.name", "ci.yml")
                .isEqualTo("$.path", ".libci/ci.yml")
                .isEqualTo("$.type", "file")
                .isEqualTo("$.encoding", "base64")
                .isEqualTo("$.content", "bmFtZTogaVxu")
                .isEqualTo("$.size", 11)
                .isEqualTo("$.downloadUrl", "http://gitea.example.com/repos/octocat/hello-world/raw/.libci/ci.yml")
                .isEqualTo("$.lastCommitSha", "commitsha");
    }

    @Test
    void preservesMultiSegmentSlashInFilepath() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/contents/dir/a/b.yml?ref=main"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                {
                                  "name": "b.yml",
                                  "path": "dir/a/b.yml",
                                  "type": "file",
                                  "encoding": "base64",
                                  "content": "YQpi",
                                  "size": 3
                                }""",
                        MediaType.APPLICATION_JSON));

        IResponse<GiteaContent> response = api.get(repoSubject(), "dir/a/b.yml", "main");

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.path", "dir/a/b.yml")
                .isEqualTo("$.size", 3);
    }

    @TableTest("""
            Scenario               | filepath  | expectMessage
            rejects path traversal | ../secret | SubPath must not escape
            rejects absolute path  | /abs      | SubPath must be relative
            """)
    void rejectsIllegalFilepath(String filepath, String expectMessage) {
        assertThatThrownBy(() -> api.get(repoSubject(), filepath, "main"))
                .as("filepath=%s", filepath)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(expectMessage);
    }

    @Test
    void getNotFoundWithErrorMessage() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/contents/ghost.yml?ref=main"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\": \"Content does not exist\"}"));

        IResponse<GiteaContent> response = api.get(repoSubject(), "ghost.yml", "main");

        server.verify();
        assertThat(response).isFailedWithStatus(404).hasMessage("Content does not exist");
    }

    @Test
    void getServerErrorUnknownMessage() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/contents/ci.yml?ref=main"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        IResponse<GiteaContent> response = api.get(repoSubject(), "ci.yml", "main");

        server.verify();
        assertThat(response).isFailedWithStatus(500).hasMessage("Failed with unknown error");
    }
}
