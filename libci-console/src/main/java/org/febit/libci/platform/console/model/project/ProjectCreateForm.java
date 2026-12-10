/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.validation.*;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;

@lombok.Getter
@lombok.Setter
public class ProjectCreateForm {

    @NotNull
    @EcmaSafeId
    private Long spaceId;

    @NotBlank
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    @Name(max = FieldLimits.MAX_NAME_LENGTH)
    private String name;

    @NotBlank
    @Slug
    private String path;

    @Nullable
    private Visibility visibility;

    @Nullable
    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String description;

    @Nullable
    private Boolean ownerSelf;

    @Nullable
    private List<@EcmaSafeId Long> owners;
}
