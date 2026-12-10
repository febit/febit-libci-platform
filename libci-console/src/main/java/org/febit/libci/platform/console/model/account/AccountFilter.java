/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.account;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;

import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.jmodel.table.TAccount;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(AccountOrderMapping.class)
public class AccountFilter implements SearchForm {

    @Nullable
    @Hidden
    @IsNotNull(TAccount.Columns.DELETED_AT)
    private final Boolean isDeleted = Boolean.FALSE;

    @Nullable
    @Size(max = FieldLimits.MAX_ACCOUNT_NAME_LENGTH)
    @Keyword(value = {
            TAccount.Columns.USERNAME,
            TAccount.Columns.DISPLAY_NAME,
    }, ignoreCase = true)
    private String q;

    @Nullable
    @Equals(TAccount.Columns.KIND)
    private AccountKind kind;

    @Nullable
    @Size(max = FieldLimits.MAX_ACCOUNT_NAME_LENGTH)
    @Equals(TAccount.Columns.USERNAME)
    private String username;

    @Nullable
    @Equals(TAccount.Columns.STATUS)
    private AccountStatus status;

}
