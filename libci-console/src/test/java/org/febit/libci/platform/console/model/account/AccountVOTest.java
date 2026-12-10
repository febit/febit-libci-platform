/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.account;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.jmodel.po.AccountPO;
import org.febit.libci.platform.jmodel.po.AccountPermissionPO;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class AccountVOTest {

    private static AccountPO account(long id, String username) {
        var po = new AccountPO();
        po.setId(id);
        po.setUsername(username);
        po.setDisplayName("Alice");
        po.setStatus(AccountStatus.ACTIVE);
        po.setKind(AccountKind.USER);
        po.setAvatarRevision(3);
        po.setCreatedAt(Instant.parse("2026-01-02T03:04:05Z"));
        po.setCreatedBy("system");
        return po;
    }

    @Test
    void accountPublicMapsEntity() {
        var vo = AccountPublicVO.of(account(7L, "alice"));

        assertEquals(7L, vo.getId());
        assertEquals("alice", vo.getUsername());
        assertEquals("Alice", vo.getDisplayName());
        assertEquals(AccountStatus.ACTIVE, vo.getStatus());
        assertEquals(AccountKind.USER, vo.getKind());
        assertEquals(3, vo.getAvatarRevision());
    }

    @Test
    void accountPublicSerializesWithoutPrivateFields() {
        Map<String, Object> body = JacksonUtils.toNamedMap(AccountPublicVO.of(account(7L, "alice")));

        assertThat(body)
                .containsKeys("id", "username", "displayName", "avatarRevision", "status", "kind")
                .containsEntry("id", 7L)
                .containsEntry("username", "alice")
                .containsEntry("kind", "USER")
                .doesNotContainKeys("mfaEnabled", "mfaEnrolledAt", "createdAt", "updatedAt",
                        "lastActiveAt", "lastLoginAt", "lastLoginIp", "createdBy", "updatedBy");
    }

    @Test
    void accountMapsEntity() {
        var vo = AccountVO.of(account(7L, "alice"));

        assertEquals(7L, vo.getId());
        assertEquals("alice", vo.getUsername());
        assertEquals("system", vo.getCreatedBy());
        assertEquals(Instant.parse("2026-01-02T03:04:05Z"), vo.getCreatedAt());
    }

    @Test
    void accountPermissionMapsEntityWithoutAccount() {
        var po = new AccountPermissionPO();
        po.setId(11L);
        po.setAccountId(7L);
        po.setCode("account:this:read");
        po.setCreatedAt(Instant.parse("2026-01-02T03:04:05Z"));
        po.setCreatedBy("system");

        var vo = AccountPermissionVO.of(po);

        assertEquals(11L, vo.getId());
        assertEquals(7L, vo.getAccountId());
        assertEquals("account:this:read", vo.getCode());
        assertEquals("system", vo.getCreatedBy());
        assertNull(vo.getAccount());
    }

    @Test
    void accountPermissionAcceptsResolvedAccount() {
        var po = new AccountPermissionPO();
        po.setId(11L);
        po.setAccountId(7L);
        var vo = AccountPermissionVO.of(po);

        vo.setAccount(AccountVO.of(account(7L, "alice")));

        assertNotNull(vo.getAccount());
        assertEquals("alice", vo.getAccount().getUsername());
    }

    @Test
    void accountPermissionSerializesNestedAccount() {
        var po = new AccountPermissionPO();
        po.setId(11L);
        po.setAccountId(7L);
        po.setCode("account:this:read");
        var vo = AccountPermissionVO.of(po);
        vo.setAccount(AccountVO.of(account(7L, "alice")));

        Map<String, Object> body = JacksonUtils.toNamedMap(vo);

        assertThat(body).containsKeys("id", "accountId", "code", "account");
        assertThat(body.get("account"))
                .asInstanceOf(InstanceOfAssertFactories.MAP)
                .containsEntry("username", "alice");
    }
}
