/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jspecify.annotations.Nullable;

public class EcmaSafeIdValidator implements ConstraintValidator<EcmaSafeId, Long> {

    @Override
    public boolean isValid(@Nullable Long value, ConstraintValidatorContext context) {
        var violation = ValidateUtils.verifyEcmaSafeId(value);
        if (violation.isPresent()) {
            ValidateUtils.reportViolation(context, violation.get());
            return false;
        }
        return true;
    }
}
