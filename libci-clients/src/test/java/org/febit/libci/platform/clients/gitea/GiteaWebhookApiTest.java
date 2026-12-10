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

import org.febit.libci.platform.clients.gitea.model.GiteaHook;
import org.febit.libci.platform.clients.gitea.model.GiteaHookCreateForm;
import org.febit.libci.platform.clients.gitea.model.GiteaHookEditForm;
import org.febit.libci.platform.common.security.SecretString;

import java.util.List;
import java.util.Map;

import static org.febit.libci.platform.clients.gitea.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.repoSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GiteaWebhookApiTest {

    private GiteaWebhookApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GiteaWebhookApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void list() {
        var responseHeaders = new HttpHeaders();
        responseHeaders.set("X-Total-Count", "99");
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/hooks?page=1&limit=10"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                [
                                  {
                                    "id": 99,
                                    "type": "gitea",
                                    "name": "ci-webhook",
                                    "active": true,
                                    "events": ["push", "pull_request"],
                                    "config": {"url": "https://ci/cb", "content_type": "json", "secret": "s"}
                                  }
                                ]""",
                        MediaType.APPLICATION_JSON).headers(responseHeaders));

        IResponse<Page<GiteaHook>> response = api.list(repoSubject(), Pagination.of(1, 10));

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.rows[0].id", 99)
                .isEqualTo("$.rows[0].type", "gitea")
                .isEqualTo("$.rows[0].config.url", "https://ci/cb");
        assertThat(response).extractingData()
                .satisfies(page -> {
                    assertEquals(1, page.getMeta().getPage());
                    assertEquals(10, page.getMeta().getSize());
                    assertEquals(99, page.getMeta().getTotal());
                });
    }

    @Test
    void create() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/hooks"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                                {
                                  "id": 99,
                                  "type": "gitea",
                                  "name": "ci-webhook",
                                  "active": true,
                                  "events": ["push", "pull_request"],
                                  "config": {"url": "https://ci/cb", "content_type": "json"}
                                }""",
                        MediaType.APPLICATION_JSON));

        var body = GiteaHookCreateForm.builder()
                .type("gitea")
                .config(Map.of("url", "https://ci/cb", "content_type", "json", "secret", "s"))
                .events(List.of("push", "pull_request"))
                .active(true)
                .name("ci-webhook")
                .build();

        IResponse<GiteaHook> response = api.create(repoSubject(), body);

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.id", 99)
                .isEqualTo("$.name", "ci-webhook")
                .isEqualTo("$.active", true);
    }

    @Test
    void patch() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/hooks/99"))
                .andExpect(method(HttpMethod.PATCH))
                // The inbound token must be top-level authorization_header; Gitea ignores it under config.
                .andExpect(content().string(containsString("\"authorization_header\":\"token t-1\"")))
                .andExpect(content().string(containsString("\"name\":\"ci-webhook\"")))
                .andRespond(withSuccess("""
                                {
                                  "id": 99,
                                  "type": "gitea",
                                  "name": "ci-webhook",
                                  "active": true,
                                  "events": ["push"],
                                  "authorization_header": "token t-1"
                                }""",
                        MediaType.APPLICATION_JSON));

        var body = GiteaHookEditForm.builder()
                .active(true)
                .authorizationHeader(SecretString.of("token t-1"))
                .name("ci-webhook")
                .config(Map.of("url", "https://ci/cb", "content_type", "json", "http_method", "post"))
                .events(List.of("push"))
                .build();

        IResponse<GiteaHook> response = api.patch(repoSubject(), 99, body);

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.id", 99)
                .isEqualTo("$.authorizationHeader", "token t-1");
    }

    @Test
    void get() {
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/hooks/99"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                {
                                  "id": 99,
                                  "type": "gitea",
                                  "name": "ci-webhook",
                                  "active": true,
                                  "events": ["push"]
                                }""",
                        MediaType.APPLICATION_JSON));

        IResponse<GiteaHook> response = api.get(repoSubject(), 99);

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.id", 99)
                .isEqualTo("$.type", "gitea");
    }

    @TableTest("""
            Scenario                 | status | body                             | expectStatus | expectMessage
            deletes successfully     | 204    |                                  | 204          |
            not found without body   | 404    |                                  | 404          | Failed with unknown error
            not found with json body | 404    | '{"message":"hook does not exist"}' | 404         | hook does not exist
            """)
    void delete(int status, String body, int expectStatus, String expectMessage) {
        var responder = withStatus(HttpStatus.valueOf(status));
        if (body != null) {
            responder = responder.body(body).contentType(MediaType.APPLICATION_JSON);
        }
        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/hooks/99"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(responder);

        var response = api.delete(repoSubject(), 99);

        server.verify();
        if (expectMessage == null) {
            assertThat(response).as("status=%s body=%s", status, body).isOkWithStatus(expectStatus);
        } else {
            assertThat(response).as("status=%s body=%s", status, body)
                    .isFailedWithStatus(expectStatus).hasMessage(expectMessage);
        }
    }
}
