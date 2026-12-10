/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.tabletest.junit.TableTest;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.febit.libci.platform.clients.gitea.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.repoSubject;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GiteaRawApiTest {

    private GiteaRawApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GiteaRawApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void get() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/raw/.libci/ci.yml?ref=main"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                build:
                                  image: maven
                                  stage: ci""",
                        MediaType.TEXT_PLAIN));

        byte[] response = api.get(repoSubject(), ".libci/ci.yml", "main");

        server.verify();
        assertArrayEquals("""
                build:
                  image: maven
                  stage: ci""".getBytes(StandardCharsets.UTF_8), response);
    }

    @Test
    void preservesMultiSegmentSlashInFilepath() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/raw/dir/a/b.yml?ref=main"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("line1\nline2", MediaType.TEXT_PLAIN));

        byte[] response = api.get(repoSubject(), "dir/a/b.yml", "main");

        server.verify();
        assertArrayEquals("line1\nline2".getBytes(StandardCharsets.UTF_8), response);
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
}
