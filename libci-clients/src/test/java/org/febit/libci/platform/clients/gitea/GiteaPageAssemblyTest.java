/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import org.febit.libci.platform.clients.gitea.model.GiteaRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GiteaPageAssemblyTest {

    @HttpExchange("/api/v1/repos")
    interface TestSearchApi {
        @GetExchange(url = "/search")
        IResponse<Page<GiteaRepository>> search(GiteaSubject subject, Pagination pagination);
    }

    @Test
    void assemblesPageFromTotalCountAndRequestPagination() {
        var mocked = ApiTestSupport.mockApi(TestSearchApi.class);
        var api = mocked.v1();
        var server = mocked.v2();

        var responseHeaders = new HttpHeaders();
        responseHeaders.set("X-Total-Count", "5252");
        server.expect(requestTo(GiteaApiTestFixtures.BASE_URL + "/api/v1/repos/search?page=2&limit=50"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[{\"name\":\"a\"},{\"name\":\"b\"}]", MediaType.APPLICATION_JSON)
                        .headers(responseHeaders));

        IResponse<Page<GiteaRepository>> response = api.search(GiteaApiTestFixtures.baseSubject(), Pagination.of(2, 50));

        server.verify();
        assertThat(response).isOk();
        assertThat(response).extractingData()
                .satisfies(page -> {
                    assertEquals(2, page.getMeta().getPage());
                    assertEquals(50, page.getMeta().getSize());
                    assertEquals(5252, page.getMeta().getTotal());
                    assertThat(page.getRows()).hasSize(2);
                });
    }
}
