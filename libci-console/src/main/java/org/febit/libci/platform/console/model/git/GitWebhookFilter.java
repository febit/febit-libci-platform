/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;

import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.jmodel.table.TGitWebhook;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;


@lombok.Getter
@lombok.Setter
public class GitWebhookFilter implements SearchForm {

    @Nullable
    @Keyword(value = {
            TGitWebhook.Columns.NAME,
    }, ignoreCase = true)
    @Size(max = 240)
    private String q;

    @Nullable
    @Equals(TGitWebhook.Columns.REPO_ID)
    @EcmaSafeId
    private Long repoId;

    @Nullable
    @Hidden
    @IsNotNull(TGitWebhook.Columns.DELETED_AT)
    private final Boolean isDeleted = Boolean.FALSE;
}
