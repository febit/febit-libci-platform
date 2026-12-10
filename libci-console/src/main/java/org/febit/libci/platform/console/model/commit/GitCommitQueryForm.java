/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.commit;

import org.febit.libci.platform.common.domain.git.GitDataSource;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class GitCommitQueryForm {

    @Nullable
    private GitDataSource source;

    @Nullable
    @Size(max = 255)
    private String ref;
}
