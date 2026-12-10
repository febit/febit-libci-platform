/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClientException;

import static org.febit.libci.platform.clients.gitlab.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.ENCODED_PROJECT;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.projectSubject;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitLabRawApiTest {

    private GitLabRawApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GitLabRawApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void getReturnsRawBytes() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT
                        + "/repository/files/docs%2Flogo.png/raw?ref=main"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(new byte[]{1, 2, 3}, MediaType.IMAGE_PNG));

        byte[] content = api.get(projectSubject(), "docs/logo.png", "main");

        server.verify();
        assertArrayEquals(new byte[]{1, 2, 3}, content);
    }

    @Test
    void failureThrowsInsteadOfReturningErrorPage() {
        server.expect(requestTo(BASE_URL + "/api/v4/projects/" + ENCODED_PROJECT
                        + "/repository/files/docs%2Flogo.png/raw?ref=main"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\": \"404 File Not Found\"}"));

        var error = assertThrows(RestClientException.class,
                () -> api.get(projectSubject(), "docs/logo.png", "main"));

        server.verify();
        Assertions.assertTrue(error.getMessage().contains("404 File Not Found"));
    }
}
