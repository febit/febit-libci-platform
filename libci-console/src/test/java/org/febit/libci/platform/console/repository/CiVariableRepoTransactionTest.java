/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.boot.auth.AuthSubject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import org.febit.libci.platform.common.domain.ci.CiVariableScope;
import org.febit.libci.platform.console.AppTestBase;
import org.febit.libci.platform.console.repository.dao.CiVariableDao;
import org.febit.libci.platform.jmodel.po.CiVariablePO;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

class CiVariableRepoTransactionTest extends AppTestBase {

    @MockitoBean
    CiVariableDao dao;

    @Autowired
    CiVariableRepo repo;

    @Test
    void scopeScopedWriteOpensTransaction() {
        var po = new CiVariablePO();
        po.setId(1L);
        po.setKey("TXN_CHECK");
        po.setScope(CiVariableScope.SYSTEM);
        when(dao.findBySystem("TXN_CHECK", "prod")).thenReturn(po);

        doAnswer(inv -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            return 1;
        }).when(dao).deleteById(eq(1L), any(AuthSubject.class));

        repo.deleteSystem("TXN_CHECK", "prod");
    }
}
