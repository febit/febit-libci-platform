/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.springframework.http.HttpHeaders;

import org.febit.libci.platform.common.web.HttpAuthScheme;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum GitLabTokenType {

    PRIVATE("PRIVATE-TOKEN", ""),
    JOB("JOB-TOKEN", ""),
    BEARER(HttpHeaders.AUTHORIZATION, HttpAuthScheme.BEARER_PREFIX),
    ;

    private final String header;
    private final String prefix;
}
