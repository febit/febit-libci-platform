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

class SlugValidatorTest {

    private final SlugValidator validator = new SlugValidator();
    private final ConstraintValidatorContext context = StubValidatorContext.create();

    @TableTest("""
            Scenario            | input      | min | max | expectValid
            null is valid       |            | 2   | 16  | true
            normal slug passes  | abc-def123 | 2   | 16  | true
            underscore rejected | abc_def    | 2   | 16  | false
            too short rejected  | ab         | 3   | 16  | false
            """)
    void isValid(String input, int min, int max, boolean expectValid) {
        var anno = mock(Slug.class);
        when(anno.min()).thenReturn(min);
        when(anno.max()).thenReturn(max);
        validator.initialize(anno);
        assertThat(validator.isValid(input, context)).as("input=%s min=%s max=%s", input, min, max).isEqualTo(expectValid);
    }
}
