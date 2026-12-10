/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import org.febit.libci.platform.common.validation.EcmaSafeId;

import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class ProjectSpaceMoveForm {

    @Nullable
    @EcmaSafeId
    private Long parentId;
}
