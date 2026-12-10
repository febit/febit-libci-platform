/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git;

import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class CommitStats {
    @Nullable
    private Integer additions;
    @Nullable
    private Integer deletions;
    @Nullable
    private Integer files;
}
