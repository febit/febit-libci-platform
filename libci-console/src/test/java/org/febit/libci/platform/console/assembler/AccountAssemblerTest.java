/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.console.model.account.AccountVO;
import org.febit.libci.platform.console.model.aware.AccountAware;
import org.febit.libci.platform.console.repository.dao.AccountDao;
import org.febit.libci.platform.jmodel.po.AccountPO;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountAssemblerTest {

    @Mock
    private AccountDao dao;

    @InjectMocks
    private AccountAssembler assembler;

    private static AccountPO account(long id, String username) {
        var po = new AccountPO();
        po.setId(id);
        po.setUsername(username);
        po.setDisplayName(username);
        po.setStatus(AccountStatus.ACTIVE);
        po.setKind(AccountKind.USER);
        po.setAvatarRevision(0);
        return po;
    }

    @Test
    void fillIgnoresNullAware() {
        assembler.fill(null);

        verifyNoInteractions(dao);
    }

    @Test
    void fillIgnoresAwareWithoutAccountId() {
        var aware = new TestAware(null);

        assembler.fill(aware);

        verifyNoInteractions(dao);
        assertNull(aware.account);
    }

    @Test
    void fillResolvesAccount() {
        when(dao.findByIds(Set.of(7L))).thenReturn(List.of(account(7L, "alice")));
        var aware = new TestAware(7L);

        assembler.fill(aware);

        assertNotNull(aware.account);
        assertEquals(7L, aware.account.getId());
        assertEquals("alice", aware.account.getUsername());
    }

    @Test
    void fillLeavesAccountNullWhenMissing() {
        when(dao.findByIds(any())).thenReturn(List.of());
        var aware = new TestAware(7L);

        assembler.fill(aware);

        assertNull(aware.account);
    }

    @Test
    void fillAllIgnoresNullOrEmptyCollection() {
        assembler.fillAll(null);
        assembler.fillAll(List.of());

        verifyNoInteractions(dao);
    }

    @Test
    void fillAllSkipsLookupWhenNoAccountId() {
        assembler.fillAll(List.of(new TestAware(null), new TestAware(null)));

        verifyNoInteractions(dao);
    }

    @Test
    void fillAllDeduplicatesIdsAndKeepsMissingAccountNull() {
        when(dao.findByIds(Set.of(7L, 8L))).thenReturn(List.of(account(7L, "alice")));
        var found = new TestAware(7L);
        var duplicate = new TestAware(7L);
        var missing = new TestAware(8L);
        var withoutId = new TestAware(null);

        assembler.fillAll(List.of(found, duplicate, missing, withoutId));

        verify(dao, times(1)).findByIds(any());
        assertNotNull(found.account);
        assertNotNull(duplicate.account);
        assertNull(missing.account);
        assertNull(withoutId.account);
    }

    private static class TestAware implements AccountAware {

        private final Long accountId;

        private AccountVO account;

        TestAware(Long accountId) {
            this.accountId = accountId;
        }

        @Override
        public Long getAccountId() {
            return accountId;
        }

        @Override
        public void setAccount(AccountVO account) {
            this.account = account;
        }
    }
}
