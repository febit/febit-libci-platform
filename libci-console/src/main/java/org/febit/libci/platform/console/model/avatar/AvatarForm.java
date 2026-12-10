/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.avatar;

import org.febit.libci.platform.common.domain.avatar.AvatarCrop;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class AvatarForm {

    @Schema(description = "Crop window; omitted takes the centered largest inscribed square")
    @Nullable
    private AvatarCrop crop;
}
