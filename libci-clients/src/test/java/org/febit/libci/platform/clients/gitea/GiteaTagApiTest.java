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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.clients.gitea.model.GiteaTag;
import org.febit.libci.platform.clients.gitea.model.GiteaTagCreateForm;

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

class GiteaTagApiTest {

    private GiteaTagApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GiteaTagApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void listOk() {
        var responseHeaders = new HttpHeaders();
        responseHeaders.set("X-Total-Count", "42");
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/tags?page=1&limit=10"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                [
                                  {
                                    "name": "v1.0",
                                    "id": "tagsha",
                                    "message": "release",
                                    "commit": {"sha": "csha", "url": "http://x/csha"}
                                  }
                                ]""",
                        MediaType.APPLICATION_JSON).headers(responseHeaders));

        IResponse<Page<GiteaTag>> response = api.list(repoSubject(), Pagination.of(1, 10));

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.rows[0].name", "v1.0")
                .isEqualTo("$.rows[0].id", "tagsha")
                .isEqualTo("$.rows[0].commit.sha", "csha");
        assertThat(response).extractingData()
                .satisfies(page -> {
                    assertEquals(1, page.getMeta().getPage());
                    assertEquals(10, page.getMeta().getSize());
                    assertEquals(42, page.getMeta().getTotal());
                });
    }

    @Test
    void getOk() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/tags/v1.0"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                {
                                  "name": "v1.0",
                                  "id": "tagsha",
                                  "commit": {"sha": "csha", "url": "http://x/csha"}
                                }""",
                        MediaType.APPLICATION_JSON));

        IResponse<GiteaTag> response = api.get(repoSubject(), "v1.0");

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.name", "v1.0")
                .isEqualTo("$.id", "tagsha")
                .isEqualTo("$.commit.sha", "csha");
    }

    @Test
    void createOk() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/tags"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                                {
                                  "name": "v2.0",
                                  "id": "tagsha2",
                                  "commit": {"sha": "csha2", "url": "http://x/csha2"}
                                }""",
                        MediaType.APPLICATION_JSON));

        var body = GiteaTagCreateForm.builder()
                .tagName("v2.0")
                .target("main")
                .message("release v2.0")
                .build();
        IResponse<GiteaTag> response = api.create(repoSubject(), body);

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.name", "v2.0")
                .isEqualTo("$.id", "tagsha2");
    }

    @Test
    void preservesSlashInTagName() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/tags/v1.0/rc"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                {
                                  "name": "v1.0/rc",
                                  "id": "tagsha3",
                                  "commit": {"sha": "csha3", "url": "http://x/csha3"}
                                }""",
                        MediaType.APPLICATION_JSON));

        IResponse<GiteaTag> response = api.get(repoSubject(), "v1.0/rc");

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.name", "v1.0/rc")
                .isEqualTo("$.id", "tagsha3");
    }

    @TableTest("""
            Scenario                      | tag
            plain tag                     | v1.0
            single slash preserved        | v1.0/rc
            multi-segment slash preserved | release/1.0/rc
            """)
    void deletePreservesFullTagPath(String tag) {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/tags/" + tag))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));

        var response = api.delete(repoSubject(), tag);

        server.verify();
        assertThat(response).as("tag=%s", tag).isOkWithStatus(204);
    }

    @Test
    void deleteNotFoundWithoutBody() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/tags/v1.0"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        var response = api.delete(repoSubject(), "v1.0");

        server.verify();
        assertThat(response).isFailedWithStatus(404).hasMessage("Failed with unknown error");
    }

    @Test
    void preservesMultiSegmentSlashInTagName() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/tags/release/1.0/rc"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                {
                                  "name": "release/1.0/rc",
                                  "id": "tagsha4",
                                  "commit": {"sha": "csha4", "url": "http://x/csha4"}
                                }""",
                        MediaType.APPLICATION_JSON));

        IResponse<GiteaTag> response = api.get(repoSubject(), "release/1.0/rc");

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.name", "release/1.0/rc")
                .isEqualTo("$.id", "tagsha4");
    }

    @TableTest("""
            Scenario               | tag       | expectMessage
            rejects path traversal | ../secret | SubPath must not escape
            rejects absolute path  | /abs      | SubPath must be relative
            """)
    void rejectsIllegalTagName(String tag, String expectMessage) {
        assertThatThrownBy(() -> api.get(repoSubject(), tag))
                .as("tag=%s", tag)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(expectMessage);
    }

    @Test
    void getNotFoundWithErrorMessage() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/tags/ghost"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\": \"Tag does not exist\"}"));

        IResponse<GiteaTag> response = api.get(repoSubject(), "ghost");

        server.verify();
        assertThat(response).isFailedWithStatus(404).hasMessage("Tag does not exist");
    }

    @Test
    void createConflictWithErrorMessage() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/tags"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.valueOf(422)).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\": \"Tag already exists\"}"));

        var body = GiteaTagCreateForm.builder()
                .tagName("v1.0")
                .target("main")
                .message("release v1.0")
                .build();
        IResponse<GiteaTag> response = api.create(repoSubject(), body);

        server.verify();
        assertThat(response).isFailedWithStatus(422).hasMessage("Tag already exists");
    }

    @Test
    void deleteServerErrorUnknownMessage() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/tags/v1.0"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        var response = api.delete(repoSubject(), "v1.0");

        server.verify();
        assertThat(response).isFailedWithStatus(500).hasMessage("Failed with unknown error");
    }
}
