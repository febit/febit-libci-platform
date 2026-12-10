/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.model;

import org.febit.libci.platform.common.security.SecretString;

/*
 * Never carries {@code refresh_token}.
 */
@lombok.Getter
@lombok.Setter
public class GitLabOAuthTokenVO {

    private SecretString accessToken;
    private Long expiresIn;
    private String tokenType;
    private String scope;
}
