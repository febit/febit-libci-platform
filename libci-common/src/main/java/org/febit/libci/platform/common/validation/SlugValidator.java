/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jspecify.annotations.Nullable;

public class SlugValidator implements ConstraintValidator<Slug, String> {

    private int min;
    private int max;

    @Override
    public void initialize(Slug anno) {
        this.min = anno.min();
        this.max = anno.max();
    }

    @Override
    public boolean isValid(@Nullable String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        var violation = ValidateUtils.verifySlug(value, min, max);
        if (violation.isPresent()) {
            ValidateUtils.reportViolation(context, violation.get());
            return false;
        }
        return true;
    }
}
