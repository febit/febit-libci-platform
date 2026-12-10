/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.domain.git.GitInstanceBaseUrls;
import org.febit.libci.platform.common.validation.FieldLimits;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class GitInstanceUpdateForm {

    @NotBlank
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    private String name;

    @Nullable
    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String description;

    @Valid
    @Nullable
    private GitInstanceBaseUrls baseUrls;

    @Nullable
    @Size(max = FieldLimits.MAX_CMDB_UID_LENGTH)
    private String cmdbUid;
}
