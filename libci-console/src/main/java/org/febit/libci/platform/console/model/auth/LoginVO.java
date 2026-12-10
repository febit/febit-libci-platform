/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.auth;

import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.model.account.AccountVO;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@Schema(
        description = "Either a session or a second-factor challenge, never both; account is present in both"
)
@lombok.Setter
@lombok.Getter
@lombok.Builder(
        builderClassName = "Builder"
)
public class LoginVO {

    @Nullable
    private SecretString token;

    @Nullable
    private Instant expireAt;

    @Nullable
    private AccountVO account;

    private boolean mfaRequired;

    @Schema(description = "Proof that the password step passed; only the second-factor endpoint accepts it")
    @Nullable
    private SecretString mfaToken;
}
