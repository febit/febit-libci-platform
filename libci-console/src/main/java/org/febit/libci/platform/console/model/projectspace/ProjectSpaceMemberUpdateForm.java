/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;

import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class ProjectSpaceMemberUpdateForm {

    @NotNull
    private ProjectSpaceRole role;

    @Nullable
    private Boolean exactly;
}
