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

import org.febit.libci.platform.clients.gitea.model.GiteaUser;
import org.febit.libci.platform.clients.gitea.model.GiteaUserCreateForm;
import org.febit.libci.platform.clients.gitea.model.GiteaUserFilter;
import org.febit.libci.platform.clients.gitea.model.GiteaUserPatchForm;
import org.febit.libci.platform.common.security.SecretString;

import static org.febit.libci.platform.clients.gitea.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.baseSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GiteaAdminUserApiTest {

    private GiteaAdminUserApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GiteaAdminUserApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void search() {
        var responseHeaders = new HttpHeaders();
        responseHeaders.set("X-Total-Count", "1");
        server.expect(requestTo(BASE_URL + "/api/v1/admin/users?page=1&limit=10&q=bot"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                                [
                                  {
                                    "id": 7,
                                    "login": "libci-bot-1",
                                    "email": "bot1@gitea.local",
                                    "is_admin": false,
                                    "active": true
                                  }
                                ]""",
                        MediaType.APPLICATION_JSON).headers(responseHeaders));

        IResponse<Page<GiteaUser>> response = api.search(
                baseSubject(), Pagination.of(1, 10), GiteaUserFilter.builder().q("bot").build());

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.rows[0].id", 7)
                .isEqualTo("$.rows[0].login", "libci-bot-1")
                .isEqualTo("$.rows[0].active", true);
        assertThat(response).extractingData()
                .satisfies(page -> {
                    assertEquals(1, page.getMeta().getPage());
                    assertEquals(10, page.getMeta().getSize());
                    assertEquals(1, page.getMeta().getTotal());
                });
    }

    @Test
    void create() {
        server.expect(requestTo(BASE_URL + "/api/v1/admin/users"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(containsString("\"password\":\"secret\"")))
                .andRespond(withSuccess("""
                                {
                                  "id": 7,
                                  "login": "libci-bot-1",
                                  "email": "bot1@gitea.local"
                                }""",
                        MediaType.APPLICATION_JSON));

        var body = GiteaUserCreateForm.builder()
                .username("libci-bot-1")
                .email("bot1@gitea.local")
                .password(SecretString.of("secret"))
                .restricted(true)
                .build();

        IResponse<GiteaUser> response = api.create(baseSubject(), body);

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.id", 7)
                .isEqualTo("$.login", "libci-bot-1");
    }

    @Test
    void patch() {
        server.expect(requestTo(BASE_URL + "/api/v1/admin/users/libci-bot-1"))
                .andExpect(method(HttpMethod.PATCH))
                .andExpect(content().string(containsString("\"password\":\"new-secret\"")))
                .andRespond(withSuccess("""
                                {
                                  "id": 7,
                                  "login": "libci-bot-1",
                                  "active": true
                                }""",
                        MediaType.APPLICATION_JSON));

        var body = GiteaUserPatchForm.builder()
                .sourceId(0L)
                .password(SecretString.of("new-secret"))
                .active(true)
                .build();

        IResponse<GiteaUser> response = api.patch(baseSubject(), "libci-bot-1", body);

        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.id", 7)
                .isEqualTo("$.active", true);
    }

    @Test
    void delete() {
        server.expect(requestTo(BASE_URL + "/api/v1/admin/users/libci-bot-1?purge=true"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));

        var response = api.delete(baseSubject(), "libci-bot-1", true);

        server.verify();
        assertThat(response).isOkWithStatus(204);
    }
}
