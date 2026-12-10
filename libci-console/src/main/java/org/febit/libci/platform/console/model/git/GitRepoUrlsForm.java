/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.validation.FieldLimits;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class GitRepoUrlsForm {

    @Nullable
    @Size(max = FieldLimits.MAX_GIT_URL_LENGTH)
    private String ssh;

    @Nullable
    @Size(max = FieldLimits.MAX_GIT_URL_LENGTH)
    private String http;

    @Nullable
    @Size(max = FieldLimits.MAX_GIT_URL_LENGTH)
    private String https;
}
