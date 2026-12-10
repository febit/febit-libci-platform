/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import org.tabletest.junit.TableTest;

import jakarta.validation.ConstraintValidatorContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NameValidatorTest {

    private final NameValidator validator = new NameValidator();
    private final ConstraintValidatorContext context = StubValidatorContext.create();

    @TableTest("""
            Scenario           | input   | max | expectValid
            null is valid      |         | 64  | true
            normal name passes | my-name | 64  | true
            blank rejected     | "   "   | 64  | false
            too long rejected  | abcd    | 3   | false
            """)
    void isValid(String input, int max, boolean expectValid) {
        var anno = mock(Name.class);
        when(anno.max()).thenReturn(max);
        validator.initialize(anno);
        assertThat(validator.isValid(input, context)).as("input=%s max=%s", input, max).isEqualTo(expectValid);
    }
}
