/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.account;

import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.SecretNotBlank;
import org.febit.libci.platform.common.validation.SecretSize;

import io.swagger.v3.oas.annotations.media.Schema;

@lombok.Getter
@lombok.Setter
public class MfaCodeForm {

    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    @SecretNotBlank
    @SecretSize(min = 6, max = 6)
    private SecretString code;
}
