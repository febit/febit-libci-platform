/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.libci.platform.common.web.HttpAuthScheme;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum GiteaTokenType {

    ACCESS("token "),
    BASIC("Basic "),
    BEARER(HttpAuthScheme.BEARER_PREFIX),
    ;

    private final String prefix;
}
