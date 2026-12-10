/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import org.febit.libci.platform.common.validation.FieldLimits;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class ProjectSpaceUpdateForm {

    @Nullable
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    private String name;

    @Nullable
    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String description;
}
