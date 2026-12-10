/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.iam;

import org.febit.libci.platform.common.security.SecretString;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@lombok.Getter
@lombok.Setter
public class IssuedCredentialTokenForm {

    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    @NotNull
    private SecretString token;
}
