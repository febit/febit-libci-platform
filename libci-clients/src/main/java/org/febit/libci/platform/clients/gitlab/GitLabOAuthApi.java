/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.febit.lang.protocol.IResponse;
import org.springframework.http.MediaType;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

import org.febit.libci.platform.clients.gitlab.model.GitLabOAuthToken;

@HttpExchange(
        value = GitLabApi.OAUTH,
        accept = GitLabApi.ACCEPT_JSON
)
public interface GitLabOAuthApi {

    @PostExchange(
            url = "/token",
            contentType = MediaType.APPLICATION_FORM_URLENCODED_VALUE
    )
    IResponse<GitLabOAuthToken> exchange(
            GitLabSubject subject,
            @RequestBody MultiValueMap<String, String> form
    );
}
