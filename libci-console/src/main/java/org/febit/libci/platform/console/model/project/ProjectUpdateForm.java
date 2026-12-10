/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.Name;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class ProjectUpdateForm {

    @Nullable
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    @Name(max = FieldLimits.MAX_NAME_LENGTH)
    private String name;

    @Nullable
    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String description;
}
