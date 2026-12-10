/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.account;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TAccount;

import java.time.Instant;

@lombok.Getter
public class AccountOrderMapping {

    @CriterionMapping(TAccount.Columns.ID)
    private Long id;
    @CriterionMapping(TAccount.Columns.USERNAME)
    private String username;
    @CriterionMapping(TAccount.Columns.DISPLAY_NAME)
    private String displayName;
    @CriterionMapping(TAccount.Columns.CREATED_AT)
    private Instant createdAt;
    @CriterionMapping(TAccount.Columns.UPDATED_AT)
    private Instant updatedAt;
}
