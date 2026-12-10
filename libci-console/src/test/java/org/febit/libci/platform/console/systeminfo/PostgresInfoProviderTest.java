/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;

import java.sql.Connection;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.libci.platform.test.mock.GenericMocks.mockProvider;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

class PostgresInfoProviderTest {

    @Test
    void transactionIsolationOfMapsKnownLevels() {
        assertEquals("NONE", PostgresInfoProvider.transactionIsolationOf(Connection.TRANSACTION_NONE));
        assertEquals("READ_UNCOMMITTED", PostgresInfoProvider.transactionIsolationOf(Connection.TRANSACTION_READ_UNCOMMITTED));
        assertEquals("READ_COMMITTED", PostgresInfoProvider.transactionIsolationOf(Connection.TRANSACTION_READ_COMMITTED));
        assertEquals("REPEATABLE_READ", PostgresInfoProvider.transactionIsolationOf(Connection.TRANSACTION_REPEATABLE_READ));
        assertEquals("SERIALIZABLE", PostgresInfoProvider.transactionIsolationOf(Connection.TRANSACTION_SERIALIZABLE));
        assertEquals("999", PostgresInfoProvider.transactionIsolationOf(999));
    }

    @Test
    void exposesPlaceholderWhenDataSourceAbsent() {
        var dsProvider = mockProvider(DataSource.class);
        when(dsProvider.getIfAvailable()).thenReturn(null);
        var cats = new PostgresInfoProvider(dsProvider).categories().toList();
        assertThat(cats).hasSize(1);
        SystemInfoCategoryVO cat = cats.get(0);
        assertEquals("middleware-postgres", cat.key());
        assertEquals(SystemInfoSensitivity.RESTRICTED, cat.sensitivity());
        assertThat(cat.items()).isEmpty();
    }
}
