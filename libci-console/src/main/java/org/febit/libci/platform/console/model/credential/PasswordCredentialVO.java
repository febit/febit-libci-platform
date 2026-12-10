/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.credential;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/*
 * Display-safe fields only: password or token must never be exposed here.
 */
@lombok.Getter
@lombok.Setter
public class PasswordCredentialVO {

    @Nullable
    private String username;
    @Nullable
    private Instant issuedAt;
    @Nullable
    private Instant expiresAt;

    public static PasswordCredentialVO of(
            @Nullable String username,
            @Nullable Instant issuedAt,
            @Nullable Instant expiresAt
    ) {
        var vo = new PasswordCredentialVO();
        vo.setUsername(username);
        vo.setIssuedAt(issuedAt);
        vo.setExpiresAt(expiresAt);
        return vo;
    }
}
