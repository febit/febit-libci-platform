/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;

import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.jmodel.table.TGitRepo;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(GitRepoOrderMapping.class)
public class GitRepoAdminFilter implements SearchForm {

    @Nullable
    @IsNotNull(TGitRepo.Columns.DELETED_AT)
    private Boolean isDeleted = Boolean.FALSE;

    @Nullable
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    @Keyword(value = TGitRepo.Columns.NAME, ignoreCase = true)
    private String q;

    @Nullable
    @EcmaSafeId
    @Equals(TGitRepo.Columns.PROJECT_ID)
    private Long projectId;

    @Nullable
    @EcmaSafeId
    @Equals(TGitRepo.Columns.INSTANCE_ID)
    private Long instanceId;

    @Nullable
    @Equals(TGitRepo.Columns.ARCHIVED)
    private Boolean archived;

    @Nullable
    @GreaterThan(TGitRepo.Columns.CREATED_AT)
    private Instant createdAfter;

    @Nullable
    @LessThan(TGitRepo.Columns.CREATED_AT)
    private Instant createdBefore;
}
