/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.account;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;

import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.jmodel.table.TAccountPermission;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(AccountPermissionOrderMapping.class)
public class AccountPermissionFilter implements SearchForm {

    @Nullable
    @Equals(TAccountPermission.Columns.ACCOUNT_ID)
    @EcmaSafeId
    private Long accountId;

    @Nullable
    @Size(max = FieldLimits.MAX_ACCOUNT_NAME_LENGTH)
    @Equals(TAccountPermission.Columns.CODE)
    private String code;

}
