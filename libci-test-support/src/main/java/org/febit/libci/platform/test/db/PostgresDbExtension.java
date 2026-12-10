/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.test.db;

import com.zaxxer.hikari.HikariDataSource;
import org.febit.common.jooq.IDao;
import org.flywaydb.core.Flyway;
import org.jooq.Configuration;
import org.jooq.SQLDialect;
import org.jooq.impl.DefaultConfiguration;
import org.jooq.impl.DefaultConnectionProvider;
import org.jooq.jpa.extensions.DefaultAnnotatedPojoMemberProvider;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolutionException;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.testcontainers.containers.GenericContainer;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

public final class PostgresDbExtension implements BeforeEachCallback, AfterEachCallback, ParameterResolver {

    private static final ThreadLocal<Connection> CONNECTION = new ThreadLocal<>();
    private static final ThreadLocal<Configuration> CONFIGURATION = new ThreadLocal<>();

    private static final GenericContainer<?> POSTGRES = PostgresTestServer.newContainer();

    private static final AtomicReference<HikariDataSource> DATA_SOURCE = new AtomicReference<>();

    public static Configuration currentConfiguration() {
        return Objects.requireNonNull(CONFIGURATION.get(), "no active PostgresDbExtension test context");
    }

    private static synchronized HikariDataSource dataSource() {
        var current = DATA_SOURCE.get();
        if (current == null) {
            POSTGRES.start();
            var created = new HikariDataSource();
            created.setJdbcUrl(PostgresTestServer.jdbcUrlOf(POSTGRES));
            created.setUsername(PostgresTestServer.USERNAME);
            created.setPassword(PostgresTestServer.PASSWORD);
            created.setMaximumPoolSize(8);
            Flyway.configure()
                    .dataSource(created)
                    .locations(PostgresTestServer.migrationsLocation())
                    .load()
                    .migrate();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                created.close();
                POSTGRES.stop();
            }));
            DATA_SOURCE.set(created);
            current = created;
        }
        return current;
    }

    private static Configuration configuration(Connection connection) {
        return new DefaultConfiguration()
                .set(new DefaultConnectionProvider(connection))
                .set(SQLDialect.POSTGRES)
                .set(new DefaultAnnotatedPojoMemberProvider());
    }

    @Override
    public void beforeEach(ExtensionContext context) throws SQLException {
        var connection = dataSource().getConnection();
        connection.setAutoCommit(false);
        CONNECTION.set(connection);
        CONFIGURATION.set(configuration(connection));
    }

    @Override
    public void afterEach(ExtensionContext context) throws SQLException {
        var connection = CONNECTION.get();
        CONNECTION.remove();
        CONFIGURATION.remove();
        if (connection == null) {
            return;
        }
        try {
            connection.rollback();
        } finally {
            connection.close();
        }
    }

    @Override
    public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
        var type = parameter.getParameter().getType();
        return type == Configuration.class
                || IDao.class.isAssignableFrom(type);
    }

    @Override
    public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
        var type = parameter.getParameter().getType();
        if (type == Configuration.class) {
            return currentConfiguration();
        }
        try {
            return type.getConstructor(Configuration.class).newInstance(currentConfiguration());
        } catch (ReflectiveOperationException e) {
            throw new ParameterResolutionException(
                    "Cannot instantiate DAO " + type.getName() + " via (Configuration) constructor", e);
        }
    }
}
