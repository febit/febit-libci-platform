/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import org.febit.libci.platform.common.domain.access.ProjectRole;
import org.febit.libci.platform.common.validation.EcmaSafeId;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

import java.util.Set;

@lombok.Getter
@lombok.Setter
public class ProjectMemberPatchForm {

    @NotNull
    @NotEmpty
    private Set<@EcmaSafeId Long> accountIds;

    @NotNull
    @NotEmpty
    private Set<ProjectRole> roles;

    @Nullable
    private Boolean exactly;
}
