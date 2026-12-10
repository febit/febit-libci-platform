/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.validation.Slug;
import org.febit.libci.platform.jmodel.table.TProjectSpace;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(ProjectSpaceOrderMapping.class)
public class ProjectSpaceAdminFilter implements SearchForm {

    @Nullable
    @IsNotNull(TProjectSpace.Columns.DELETED_AT)
    private Boolean isDeleted = Boolean.FALSE;

    @Nullable
    @Keyword(value = {
            TProjectSpace.Columns.NAME,
    }, ignoreCase = true)
    @Size(max = 240)
    private String q;

    @Nullable
    @EcmaSafeId
    @Equals(TProjectSpace.Columns.PARENT_ID)
    private Long parentId;

    @Nullable
    @Slug
    @Equals(TProjectSpace.Columns.PATH)
    private String path;

    @Nullable
    @In(TProjectSpace.Columns.VISIBILITY)
    private List<Visibility> visibilities;

    @Nullable
    @Size(max = 240)
    @Equals(TProjectSpace.Columns.FULL_PATH)
    private String fullPath;
}
