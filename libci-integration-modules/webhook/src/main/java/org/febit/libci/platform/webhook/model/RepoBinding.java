/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;

public record RepoBinding(
        Long id,
        String path,
        GitInstanceKind kind
) {
}
