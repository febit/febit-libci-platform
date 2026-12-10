/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.util.LinkedMultiValueMap;

import org.febit.libci.platform.clients.gitlab.model.GitLabOAuthToken;

import static org.febit.libci.platform.clients.gitlab.ApiTestSupport.mockApi;
import static org.febit.libci.platform.clients.gitlab.GitLabApiTestFixtures.baseSubject;
import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitLabOAuthApiTest {

    private GitLabOAuthApi api;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        var mocked = mockApi(GitLabOAuthApi.class);
        api = mocked.v1();
        server = mocked.v2();
    }

    @Test
    void exchange() {
        server.expect(requestTo("https://gitlab.example.com/oauth/token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                          "access_token": "oauth-secret",
                          "token_type": "bearer",
                          "expires_in": 7200,
                          "refresh_token": "refresh-secret",
                          "created_at": 1607635748
                        }""", MediaType.APPLICATION_JSON));

        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "authorization_code");
        form.add("code", "code");
        IResponse<GitLabOAuthToken> response = api.exchange(baseSubject(), form);

        server.verify();
        assertThat(response).isOk();
        assertThat(response).extracting(GitLabOAuthToken::tokenType).isEqualTo("bearer");
        assertThat(response).extracting(GitLabOAuthToken::expiresIn).isEqualTo(7200L);
        assertThat(response).extracting(GitLabOAuthToken::createdAt).isEqualTo(1607635748L);
        assertThat(response).extracting(token -> token.accessToken().reveal()).isEqualTo("oauth-secret");
    }

    @Test
    void authorizeUrlWithoutPkce() {
        var url = GitLabApi.authorizeUrl(
                "https://gitlab.example.com", "client", "read_user", "https://libci/cb"
        );

        Assertions.assertEquals(
                "https://gitlab.example.com/oauth/authorize?response_type=code&client_id=client"
                        + "&redirect_uri=https%3A%2F%2Flibci%2Fcb&scope=read_user",
                url
        );
    }

    @Test
    void authorizeUrlIncludesPkce() {
        var url = GitLabApi.authorizeUrl(
                "https://gitlab.example.com/", "client", "read_user api", "https://libci/cb", "state-1", "challenge"
        );

        Assertions.assertEquals(
                "https://gitlab.example.com/oauth/authorize?response_type=code&client_id=client"
                        + "&redirect_uri=https%3A%2F%2Flibci%2Fcb&scope=read_user+api&state=state-1"
                        + "&code_challenge=challenge&code_challenge_method=S256",
                url
        );
    }
}
