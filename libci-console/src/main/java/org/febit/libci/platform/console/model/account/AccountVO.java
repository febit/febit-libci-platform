/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.account;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.jmodel.po.AccountPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@JsonPropertyOrder({
        "id",
})
public class AccountVO {

    private Long id;
    private String username;
    private String displayName;
    private AccountStatus status;
    private AccountKind kind;
    @Nullable
    private Boolean mfaEnabled;
    @Nullable
    private Instant mfaEnrolledAt;
    private int avatarRevision;
    private Instant createdAt;
    private Instant updatedAt;
    @Nullable
    private Instant lastActiveAt;
    @Nullable
    private Instant lastLoginAt;
    @Nullable
    private String lastLoginIp;
    private String createdBy;
    private String updatedBy;

    public static AccountVO of(AccountPO entity) {
        var vo = new AccountVO();
        vo.id = entity.getId();
        vo.username = entity.getUsername();
        vo.displayName = entity.getDisplayName();
        vo.status = entity.getStatus();
        vo.kind = entity.getKind();
        vo.mfaEnabled = entity.getMfaEnabled();
        vo.mfaEnrolledAt = entity.getMfaEnrolledAt();
        vo.avatarRevision = entity.getAvatarRevision();
        vo.createdAt = entity.getCreatedAt();
        vo.updatedAt = entity.getUpdatedAt();
        vo.createdBy = entity.getCreatedBy();
        vo.updatedBy = entity.getUpdatedBy();
        return vo;
    }

    public void fillLastActiveAt(@Nullable Instant lastActiveAt) {
        this.lastActiveAt = lastActiveAt;
    }

    public void fillLastLogin(@Nullable Instant lastLoginAt, @Nullable String lastLoginIp) {
        this.lastLoginAt = lastLoginAt;
        this.lastLoginIp = lastLoginIp;
    }
}
