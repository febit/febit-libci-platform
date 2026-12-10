/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.config;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.PositiveDuration;

import jakarta.validation.constraints.NotNull;

import java.lang.reflect.Field;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JobFetchPropsTest {

    private static final String[] DURATION_FIELDS = {
            "timeout", "pollTimeout", "cooldownBase", "cooldownCap",
            "statsInterval", "statsStuckAfter", "reconcileInterval"
    };

    private static final JobFetchProps.H2Props H2 =
            new JobFetchProps.H2Props("jdbc:h2:mem:unused", "sa", SecretString.of(""), 8);

    private static JobFetchProps props(Duration cooldownBase, Duration cooldownCap) {
        return new JobFetchProps(
                Duration.ofSeconds(15), Duration.ofSeconds(5), 64,
                cooldownBase, cooldownCap,
                Duration.ofSeconds(30), Duration.ofMinutes(5), 10,
                Duration.ofMinutes(5), H2);
    }

    private static Field field(String name) throws NoSuchFieldException {
        return JobFetchProps.class.getDeclaredField(name);
    }

    @Test
    void everyDurationCarriesNotNullAndPositiveDuration() throws NoSuchFieldException {
        for (var name : DURATION_FIELDS) {
            var field = field(name);
            assertNotNull(field.getAnnotation(NotNull.class), name);
            assertNotNull(field.getAnnotation(PositiveDuration.class), name);
        }
    }

    @Test
    void rejectsCooldownBaseExceedingCap() {
        assertThrows(IllegalArgumentException.class,
                () -> props(Duration.ofSeconds(60), Duration.ofSeconds(30)));
    }

    @Test
    void acceptsValidConfig() {
        assertDoesNotThrow(() -> props(Duration.ofSeconds(2), Duration.ofSeconds(60)));
    }
}
