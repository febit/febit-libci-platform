/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import org.febit.libci.platform.common.security.SecretString;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jspecify.annotations.Nullable;

public class SecretSizeValidator implements ConstraintValidator<SecretSize, @Nullable SecretString> {

    private int min;
    private int max;

    @Override
    public void initialize(SecretSize constraintAnnotation) {
        min = constraintAnnotation.min();
        max = constraintAnnotation.max();
    }

    @Override
    public boolean isValid(@Nullable SecretString value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        var size = value.length();
        return size >= min && size <= max;
    }
}
