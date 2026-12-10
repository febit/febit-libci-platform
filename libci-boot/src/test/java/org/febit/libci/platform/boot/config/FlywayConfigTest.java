/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class FlywayConfigTest {

    private final FlywayConfig config = new FlywayConfig();

    @Test
    void migrateModeAppliesMigrations() {
        var flyway = mock(Flyway.class);

        config.flywayMigrationStrategy(new FlywayProps(FlywayProps.Mode.MIGRATE))
                .migrate(flyway);

        verify(flyway).migrate();
    }

    @Test
    void validateModeOnlyChecks() {
        var flyway = mock(Flyway.class);

        config.flywayMigrationStrategy(new FlywayProps(FlywayProps.Mode.VALIDATE))
                .migrate(flyway);

        verify(flyway).validate();
    }

    @Test
    void noopModeTouchesNothing() {
        var flyway = mock(Flyway.class);

        config.flywayMigrationStrategy(new FlywayProps(FlywayProps.Mode.NOOP))
                .migrate(flyway);

        verifyNoInteractions(flyway);
    }

    @Test
    void nullModeDefaultsToValidate() {
        var flyway = mock(Flyway.class);

        config.flywayMigrationStrategy(new FlywayProps(null))
                .migrate(flyway);

        verify(flyway).validate();
    }
}
