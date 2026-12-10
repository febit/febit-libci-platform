/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.Slug;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@lombok.Getter
@lombok.Setter
public class ProjectSpacePathForm {

    @NotBlank
    @Slug
    @Size(max = FieldLimits.MAX_SLUG_LENGTH)
    private String path;
}
