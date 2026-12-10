/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.Slug;
import org.febit.libci.platform.jmodel.table.TGitInstance;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;


@lombok.Getter
@lombok.Setter
@OrderMappingBy(GitInstanceOrderMapping.class)
public class GitInstanceFilter implements SearchForm {

    @Nullable
    @Hidden
    @IsNotNull(TGitInstance.Columns.DELETED_AT)
    private final Boolean isDeleted = Boolean.FALSE;

    @Nullable
    @Keyword(value = {
            TGitInstance.Columns.SLUG,
            TGitInstance.Columns.NAME,
            TGitInstance.Columns.DESCRIPTION,
    }, ignoreCase = true)
    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String q;

    @Nullable
    @Equals(TGitInstance.Columns.SLUG)
    @Slug
    private String slug;

    @Nullable
    @Equals(TGitInstance.Columns.ENABLED)
    private Boolean enabled;

    @Nullable
    @Equals(TGitInstance.Columns.KIND)
    private GitInstanceKind kind;

    @Nullable
    @Equals(TGitInstance.Columns.NAME)
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    private String name;

    @Nullable
    @Equals(TGitInstance.Columns.CMDB_UID)
    @Size(max = FieldLimits.MAX_CMDB_UID_LENGTH)
    private String cmdbUid;
}
