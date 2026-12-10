/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.test.db;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Valkey container definition. Hash field TTL ({@code HEXPIRE}) requires 7.4+.
 */
public final class ValkeyTestServer {

    public static final String IMAGE = "valkey/valkey:9.1-alpine";
    public static final int PORT = 6379;

    private ValkeyTestServer() {
    }

    public static GenericContainer<?> newContainer() {
        return new GenericContainer<>(DockerImageName.parse(IMAGE))
                .withExposedPorts(PORT);
    }

    public static String hostOf(GenericContainer<?> container) {
        return container.getHost();
    }

    public static int portOf(GenericContainer<?> container) {
        return container.getMappedPort(PORT);
    }
}
