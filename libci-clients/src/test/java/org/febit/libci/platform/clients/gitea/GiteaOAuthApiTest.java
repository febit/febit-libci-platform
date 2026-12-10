/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.util.LinkedMultiValueMap;

import org.febit.libci.platform.clients.gitea.model.GiteaBaseSubject;
import org.febit.libci.platform.clients.gitea.model.GiteaOAuthToken;

import static org.febit.libci.platform.clients.gitea.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitea.GiteaApiTestFixtures.BASE_URL;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GiteaOAuthApiTest {

    private GiteaOAuthApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GiteaOAuthApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    private static LinkedMultiValueMap<String, String> form() {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "authorization_code");
        form.add("code", "code-1");
        form.add("code_verifier", "verifier-1");
        form.add("client_id", "client-1");
        form.add("client_secret", "secret-1");
        form.add("redirect_uri", "https://ci.example.com/callback");
        return form;
    }

    private static GiteaBaseSubject subject() {
        return GiteaBaseSubject.builder().baseUrl(BASE_URL).build();
    }

    @Test
    void exchangeSendsFormAndMapsToken() {
        server.expect(requestTo(BASE_URL + "/login/oauth/access_token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(content().string(String.join("&",
                        "grant_type=authorization_code",
                        "code=code-1",
                        "code_verifier=verifier-1",
                        "client_id=client-1",
                        "client_secret=secret-1",
                        "redirect_uri=https%3A%2F%2Fci.example.com%2Fcallback"
                )))
                .andRespond(withSuccess("""
                                {
                                  "access_token": "tok-1",
                                  "token_type": "Bearer",
                                  "expires_in": 3600,
                                  "scope": "read:repository",
                                  "refresh_token": "must-not-escape"
                                }
                                """,
                        MediaType.APPLICATION_JSON));

        var response = api.exchange(subject(), form());

        server.verify();
        assertThat(response).isOkWithStatus(200)
                .extracting(token -> token.accessToken().reveal()).isEqualTo("tok-1");
        assertThat(response).extracting(GiteaOAuthToken::tokenType).isEqualTo("Bearer");
        assertThat(response).extracting(GiteaOAuthToken::expiresIn).isEqualTo(3600L);
        assertThat(response).extracting(GiteaOAuthToken::scope).isEqualTo("read:repository");
    }

    @Test
    void exchangeReturnsFailedResponseForBadRequest() {
        server.expect(requestTo(BASE_URL + "/login/oauth/access_token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\":\"invalid code\"}"));

        var response = api.exchange(subject(), form());

        server.verify();
        assertThat(response).isFailedWithStatus(400).hasMessage("invalid code");
    }

    @Test
    void authorizeUrlEncodesStaticParams() {
        var url = GiteaApi.authorizeUrl(
                BASE_URL + "/", "client 1", "read:user", "https://ci.example.com/callback");

        Assertions.assertThat(url)
                .startsWith(BASE_URL + "/login/oauth/authorize?response_type=code")
                .contains("&client_id=client+1")
                .contains("&redirect_uri=https%3A%2F%2Fci.example.com%2Fcallback")
                .contains("&scope=read%3Auser")
                .endsWith("&code_challenge_method=S256");
    }
}
