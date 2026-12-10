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

@lombok.Getter
@JsonPropertyOrder({
        "id",
})
public class AccountPublicVO {

    private Long id;
    private String username;
    private String displayName;
    private AccountStatus status;
    private AccountKind kind;
    private int avatarRevision;

    public static AccountPublicVO of(AccountPO entity) {
        var vo = new AccountPublicVO();
        vo.id = entity.getId();
        vo.username = entity.getUsername();
        vo.displayName = entity.getDisplayName();
        vo.status = entity.getStatus();
        vo.kind = entity.getKind();
        vo.avatarRevision = entity.getAvatarRevision();
        return vo;
    }
}
