/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

public interface GitInstanceAdminCredentialInput {

    @Nullable
    String getUsername();

    @Nullable
    SecretString getAccessToken();
}
