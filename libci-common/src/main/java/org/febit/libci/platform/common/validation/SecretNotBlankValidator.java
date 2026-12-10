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

public class SecretNotBlankValidator implements ConstraintValidator<SecretNotBlank, @Nullable SecretString> {

    @Override
    public boolean isValid(@Nullable SecretString value, ConstraintValidatorContext context) {
        return value != null && !value.isBlank();
    }
}
