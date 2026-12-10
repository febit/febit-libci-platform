/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.Slug;
import org.febit.libci.platform.jmodel.table.TProject;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(ProjectOrderMapping.class)
public class ProjectAdminFilter implements SearchForm {

    @Nullable
    @IsNotNull(TProject.Columns.DELETED_AT)
    private Boolean isDeleted = Boolean.FALSE;

    @Nullable
    @Keyword(value = {
            TProject.Columns.NAME,
            TProject.Columns.DESCRIPTION,
    }, ignoreCase = true)
    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String q;

    @Nullable
    @EcmaSafeId
    @Equals(TProject.Columns.SPACE_ID)
    private Long spaceId;

    @Nullable
    @In(TProject.Columns.SPACE_ID)
    private List<@EcmaSafeId Long> spaceIds;

    @Nullable
    @Slug
    @Equals(TProject.Columns.PATH)
    private String path;

    @Nullable
    @In(TProject.Columns.VISIBILITY)
    private List<Visibility> visibilities;

    @Nullable
    @Size(max = 240)
    @Equals(TProject.Columns.FULL_PATH)
    private String fullPath;
}
