/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import org.febit.libci.platform.common.domain.access.Visibility;

import jakarta.validation.constraints.NotNull;

@lombok.Getter
@lombok.Setter
public class ProjectSpaceVisibilityForm {

    @NotNull
    private Visibility visibility;
}
