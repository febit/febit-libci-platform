/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfo;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategory;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoData;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoValueType;
import org.febit.libci.platform.common.systeminfo.SystemInfoProvider;
import org.febit.libci.platform.common.systeminfo.SystemInfoSupport;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.sql.Connection;
import java.util.stream.Stream;
import javax.sql.DataSource;

@Slf4j
@Order(SystemInfoProvider.ORDER_MIDDLEWARE)
@Component
@lombok.RequiredArgsConstructor
public class PostgresInfoProvider implements SystemInfoProvider {

    private static final String KEY = "middleware-postgres";
    private static final String TITLE = "PostgreSQL";

    private final ObjectProvider<DataSource> dataSourceProvider;

    private static PostgresInfo describe(Connection c, DataSource ds) {
        try {
            var meta = c.getMetaData();
            var b = PostgresInfo.builder()
                    .jdbcUrl(SystemInfoSupport.maskUrl(meta.getURL()))
                    .database(c.getCatalog())
                    .driver(meta.getDriverName())
                    .serverVersion(meta.getDatabaseProductVersion())
                    .schema(c.getSchema())
                    .transactionIsolation(transactionIsolationOf(c.getTransactionIsolation()));
            if (ds instanceof HikariDataSource hikari) {
                b.poolName(hikari.getPoolName())
                        .poolMax(hikari.getMaximumPoolSize())
                        .poolMinIdle(hikari.getMinimumIdle());
            }
            return b.build();
        } catch (Exception e) {
            log.warn("[System] PostgreSQL metadata read failed", e);
            return PostgresInfo.builder().build();
        }
    }

    static String transactionIsolationOf(int level) {
        return switch (level) {
            case Connection.TRANSACTION_NONE -> "NONE";
            case Connection.TRANSACTION_READ_UNCOMMITTED -> "READ_UNCOMMITTED";
            case Connection.TRANSACTION_READ_COMMITTED -> "READ_COMMITTED";
            case Connection.TRANSACTION_REPEATABLE_READ -> "REPEATABLE_READ";
            case Connection.TRANSACTION_SERIALIZABLE -> "SERIALIZABLE";
            default -> String.valueOf(level);
        };
    }

    @Override
    public Stream<SystemInfoCategoryVO> categories() {
        var ds = dataSourceProvider.getIfAvailable();
        if (ds == null) {
            return Stream.of(SystemInfoCategoryVO.ofUnavailable(PostgresInfo.class));
        }
        try (var c = ds.getConnection()) {
            return Stream.of(SystemInfoCategoryVO.of(describe(c, ds)));
        } catch (Exception e) {
            log.warn("[System] PostgreSQL metadata unavailable", e);
            return Stream.of(SystemInfoCategoryVO.of(PostgresInfo.builder().build()));
        }
    }

    @SystemInfoCategory(key = KEY, title = TITLE, sensitivity = SystemInfoSensitivity.RESTRICTED)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record PostgresInfo(
            @SystemInfo(type = SystemInfoValueType.URL) @Nullable String jdbcUrl,
            @Nullable String database,
            String driver,
            String serverVersion,
            @Nullable String schema,
            String transactionIsolation,
            @Nullable String poolName,
            @Nullable Integer poolMax,
            @Nullable Integer poolMinIdle
    ) implements SystemInfoData {
    }
}
