/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintValidatorContext;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class PositiveDurationValidatorTest {

    private final ConstraintValidatorContext context = StubValidatorContext.create();
    private final PositiveDurationValidator validator = new PositiveDurationValidator();

    @Test
    void nullIsLeftToNotNull() {
        assertThat(validator.isValid(null, context)).isTrue();
    }

    @Test
    void rejectsZeroAndNegative() {
        assertThat(validator.isValid(Duration.ZERO, context)).isFalse();
        assertThat(validator.isValid(Duration.ofSeconds(-1), context)).isFalse();
    }

    @Test
    void acceptsPositiveDurations() {
        assertThat(validator.isValid(Duration.ofNanos(1), context)).isTrue();
        assertThat(validator.isValid(Duration.ofSeconds(1), context)).isTrue();
    }
}
