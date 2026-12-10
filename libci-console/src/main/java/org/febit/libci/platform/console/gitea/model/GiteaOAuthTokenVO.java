/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.model;

import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

/*
 * Never carries {@code refresh_token}.
 */
@lombok.Getter
@lombok.Setter
public class GiteaOAuthTokenVO {

    private SecretString accessToken;
    private @Nullable Long expiresIn;
    private String tokenType;
    private String scope;
}
