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
import org.febit.libci.platform.jmodel.table.TGitWebhook;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(GitWebhookAdminOrderMapping.class)
public class GitWebhookAdminFilter implements SearchForm {

    @Nullable
    @IsNotNull(TGitWebhook.Columns.DELETED_AT)
    private Boolean isDeleted = Boolean.FALSE;

    @Nullable
    @Size(max = FieldLimits.MAX_WEBHOOK_NAME_LENGTH)
    @Keyword(value = TGitWebhook.Columns.NAME, ignoreCase = true)
    private String q;

    @Nullable
    @EcmaSafeId
    @Equals(TGitWebhook.Columns.REPO_ID)
    private Long repoId;

    @Nullable
    @Equals(TGitWebhook.Columns.ENABLED)
    private Boolean enabled;

    @Nullable
    @GreaterThan(TGitWebhook.Columns.CREATED_AT)
    private Instant createdAfter;

    @Nullable
    @LessThan(TGitWebhook.Columns.CREATED_AT)
    private Instant createdBefore;
}
