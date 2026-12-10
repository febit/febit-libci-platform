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

import org.febit.libci.platform.clients.gitea.model.GiteaAccessToken;
import org.febit.libci.platform.clients.gitea.model.GiteaUserTokenCreateForm;

import java.util.List;

import static org.febit.libci.platform.clients.gitea.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.baseSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GiteaUserTokenApiTest {

    private GiteaUserTokenApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GiteaUserTokenApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void list() {
        var responseHeaders = new HttpHeaders();
        responseHeaders.set("X-Total-Count", "1");
        server.expect(requestTo(BASE_URL + "/api/v1/users/libci-bot-1/tokens?page=1&limit=10"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                [
                                  {
                                    "id": 11,
                                    "name": "pull-repo-7",
                                    "scopes": ["read:repository"],
                                    "token_last_eight": "a1b2c3d4"
                                  }
                                ]""",
                        MediaType.APPLICATION_JSON).headers(responseHeaders));

        IResponse<Page<GiteaAccessToken>> response = api.list(baseSubject(), "libci-bot-1", Pagination.of(1, 10));

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.rows[0].id", 11)
                .isEqualTo("$.rows[0].name", "pull-repo-7")
                .isEqualTo("$.rows[0].scopes[0]", "read:repository");
        assertThat(response).extractingData()
                .satisfies(page -> {
                    assertEquals(1, page.getMeta().getPage());
                    assertEquals(10, page.getMeta().getSize());
                    assertEquals(1, page.getMeta().getTotal());
                });
    }

    @Test
    void create() {
        server.expect(requestTo(BASE_URL + "/api/v1/users/libci-bot-1/tokens"))
                .andExpect(method(HttpMethod.POST))
                // Gitea returns the plaintext token under "sha1"; there is no "token" key.
                .andRespond(withSuccess("""
                                {
                                  "id": 11,
                                  "name": "pull-repo-7",
                                  "sha1": "gitea_pat_xxxxx",
                                  "token_last_eight": "at_xxxxx",
                                  "scopes": ["read:repository"]
                                }""",
                        MediaType.APPLICATION_JSON));

        var body = GiteaUserTokenCreateForm.builder()
                .name("pull-repo-7")
                .scopes(List.of("read:repository"))
                .build();

        IResponse<GiteaAccessToken> response = api.create(baseSubject(), "libci-bot-1", body);

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.id", 11)
                .isEqualTo("$.name", "pull-repo-7")
                .isEqualTo("$.sha1", "gitea_pat_xxxxx");
        assertThat(response).extracting(token -> token.token().reveal()).isEqualTo("gitea_pat_xxxxx");
    }

    @Test
    void delete() {
        server.expect(requestTo(BASE_URL + "/api/v1/users/libci-bot-1/tokens/11"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));

        var response = api.delete(baseSubject(), "libci-bot-1", "11");

        server.verify();
        assertThat(response).isOkWithStatus(204);
    }
}
