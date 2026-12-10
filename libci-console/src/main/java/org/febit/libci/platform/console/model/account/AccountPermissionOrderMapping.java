/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.account;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TAccountPermission;

import java.time.Instant;

@lombok.Getter
public class AccountPermissionOrderMapping {

    @CriterionMapping(TAccountPermission.Columns.ID)
    private Long id;
    @CriterionMapping(TAccountPermission.Columns.CODE)
    private String code;
    @CriterionMapping(TAccountPermission.Columns.ACCOUNT_ID)
    private Long accountId;
    @CriterionMapping(TAccountPermission.Columns.CREATED_AT)
    private Instant createdAt;
    @CriterionMapping(TAccountPermission.Columns.UPDATED_AT)
    private Instant updatedAt;
}
