/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.test.db;

import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import lombok.Getter;
import lombok.experimental.Accessors;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

/**
 * One PostgreSQL container per test JVM; tests must not stop it, later classes would break.
 */
@Accessors(fluent = true)
public class PostgresTestServer {

    static final String USERNAME = "test";
    static final String PASSWORD = "test";

    private static final AtomicReference<PostgresTestServer> INSTANCE = new AtomicReference<>();

    private final GenericContainer<?> container;

    @Getter
    private final String jdbcUrl;

    private PostgresTestServer() {
        this.container = newContainer();
        container.start();
        this.jdbcUrl = jdbcUrlOf(container);

        var migrateDs = new HikariDataSource();
        migrateDs.setJdbcUrl(jdbcUrl);
        migrateDs.setUsername(USERNAME);
        migrateDs.setPassword(PASSWORD);
        Flyway.configure()
                .dataSource(migrateDs)
                .locations(migrationsLocation())
                .load()
                .migrate();
        migrateDs.close();

        Runtime.getRuntime().addShutdownHook(new Thread(container::stop));
    }

    public static synchronized PostgresTestServer instance() {
        var current = INSTANCE.get();
        if (current == null) {
            current = new PostgresTestServer();
            INSTANCE.set(current);
        }
        return current;
    }

    private static final int POSTGRES_PORT = 5432;

    static GenericContainer<?> newContainer() {
        return new GenericContainer<>(DockerImageName.parse("febit/libci-postgres:18-devenv"))
                .withExposedPorts(POSTGRES_PORT)
                .withEnv("POSTGRES_USER", USERNAME)
                .withEnv("POSTGRES_PASSWORD", PASSWORD)
                .withEnv("POSTGRES_DB", "test")
                // The port accepts connections before initdb finishes: without this wait the first
                // connection dies with "FATAL: the database system is starting up" (seen twice per boot).
                .waitingFor(Wait.forLogMessage(".*database system is ready to accept connections.*\\n", 2));
    }

    static String jdbcUrlOf(GenericContainer<?> container) {
        return "jdbc:postgresql://" + container.getHost()
                + ":" + container.getMappedPort(POSTGRES_PORT) + "/test";
    }

    static String migrationsLocation() {
        return "filesystem:" + migrationsDir();
    }

    private static Path migrationsDir() {
        var dir = Path.of(System.getProperty("user.dir"));
        for (int i = 0; i < 4 && dir != null; i++) {
            var candidate = dir.resolve("db/migration");
            if (Files.isDirectory(candidate)) {
                return candidate.toAbsolutePath();
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("db/migration not found from " + System.getProperty("user.dir"));
    }
}
