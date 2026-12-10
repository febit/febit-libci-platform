/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.validation.FieldLimits;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class GitRepoBasicForm {

    @Nullable
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    private String name;

    @NotBlank
    @Size(max = FieldLimits.MAX_SLUG_LENGTH)
    private String path;

    @Nullable
    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String description;

    @Nullable
    @Size(max = FieldLimits.MAX_CMDB_UID_LENGTH)
    private String cmdbUid;
}
