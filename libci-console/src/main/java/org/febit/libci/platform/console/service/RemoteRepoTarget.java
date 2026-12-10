/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.security.SecretString;

public record RemoteRepoTarget(
        GitInstanceKind kind,
        String apiBaseUrl,
        String path,
        String username,
        SecretString secret
) {
}
