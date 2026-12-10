/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import jakarta.validation.ConstraintValidatorContext;

final class StubValidatorContext {

    private StubValidatorContext() {
    }

    static ConstraintValidatorContext create() {
        var ctx = Mockito.mock(ConstraintValidatorContext.class);
        var builder = Mockito.mock(ConstraintValidatorContext.ConstraintViolationBuilder.class);
        Mockito.when(ctx.buildConstraintViolationWithTemplate(ArgumentMatchers.anyString())).thenReturn(builder);
        Mockito.when(builder.addConstraintViolation()).thenReturn(ctx);
        return ctx;
    }
}
