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

class NamespaceNameValidatorTest {

    private final NamespaceNameValidator validator = new NamespaceNameValidator();
    private final ConstraintValidatorContext context = StubValidatorContext.create();

    @TableTest("""
            Scenario                    | input    | min | max | expectValid
            null is valid               |          | 2   | 32  | true
            normal namespace name passes| prod-env | 2   | 32  | true
            illegal char rejected       | env@name | 2   | 32  | false
            too short rejected          | ab       | 3   | 32  | false
            """)
    void isValid(String input, int min, int max, boolean expectValid) {
        var anno = mock(NamespaceName.class);
        when(anno.min()).thenReturn(min);
        when(anno.max()).thenReturn(max);
        validator.initialize(anno);
        assertThat(validator.isValid(input, context)).as("input=%s min=%s max=%s", input, min, max).isEqualTo(expectValid);
    }
}
