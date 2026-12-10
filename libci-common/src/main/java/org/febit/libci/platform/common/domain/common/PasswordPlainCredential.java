/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.common;

import org.febit.libci.platform.common.security.SecretString;

public record PasswordPlainCredential(
        String username,
        SecretString password
) {
}
