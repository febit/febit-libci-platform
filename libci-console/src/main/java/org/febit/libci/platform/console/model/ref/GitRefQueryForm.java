/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ref;

import org.febit.libci.platform.common.domain.git.GitDataSource;
import org.febit.libci.platform.common.domain.git.GitRefKind;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class GitRefQueryForm {

    @Nullable
    private GitDataSource source;

    @Nullable
    private GitRefKind kind;

    @Nullable
    @Size(max = 240)
    private String q;
}
