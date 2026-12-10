/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.Slug;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;

@lombok.Getter
@lombok.Setter
public class ProjectSpaceCreateForm {

    @NotBlank
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    private String name;

    @NotBlank
    @Slug
    private String path;

    @Nullable
    private Visibility visibility;

    @Nullable
    @EcmaSafeId
    private Long parentId;

    @Nullable
    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String description;

    @Schema(description = "Add the current user as space Owner; defaults to true")
    @Nullable
    private Boolean ownerSelf;

    @Schema(description = "Extra accounts to add as space Owners; not validated to exist")
    @Nullable
    private List<@EcmaSafeId Long> owners;
}
