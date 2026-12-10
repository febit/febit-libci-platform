/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import org.tabletest.junit.TableTest;

import jakarta.validation.ConstraintValidatorContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

class EcmaSafeIdValidatorTest {

    private final EcmaSafeIdValidator validator = new EcmaSafeIdValidator();
    private final ConstraintValidatorContext context = StubValidatorContext.create();

    @TableTest("""
            Scenario                | input             | expectValid
            absent is valid         |                   | true
            zero rejected           | 0                 | false
            negative rejected       | -1                | false
            normal id passes        | 12345             | true
            js safe upper passes    | 9007199254740991  | true
            beyond js safe rejected | 9007199254740992  | false
            """)
    void isValid(String input, boolean expectValid) {
        Long value = input == null || input.isBlank() ? null : Long.valueOf(input);
        assertThat(validator.isValid(value, context)).as("input=%s", input).isEqualTo(expectValid);
    }

    @TableTest("""
            Scenario                | input
            zero rejected           | 0
            beyond js safe rejected | 9007199254740992
            """)
    void reportsViolation(String input) {
        var localContext = StubValidatorContext.create();
        validator.isValid(Long.valueOf(input), localContext);
        verify(localContext).disableDefaultConstraintViolation();
        verify(localContext).buildConstraintViolationWithTemplate(
                "ID must be greater than 0 and within ECMAScript safe integer range");
    }
}
