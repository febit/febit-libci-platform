/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.account;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.console.model.aware.AccountAware;
import org.febit.libci.platform.jmodel.po.AccountPermissionPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@JsonPropertyOrder({
        "id",
})
public class AccountPermissionVO implements AccountAware {

    private Long id;
    private Long accountId;
    private String code;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;

    @Nullable
    private AccountVO account;

    public static AccountPermissionVO of(AccountPermissionPO entity) {
        var vo = new AccountPermissionVO();
        vo.id = entity.getId();
        vo.accountId = entity.getAccountId();
        vo.code = entity.getCode();
        vo.createdAt = entity.getCreatedAt();
        vo.updatedAt = entity.getUpdatedAt();
        vo.createdBy = entity.getCreatedBy();
        vo.updatedBy = entity.getUpdatedBy();
        return vo;
    }

    @Override
    public void setAccount(@Nullable AccountVO account) {
        this.account = account;
    }
}
