/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import org.febit.libci.platform.common.git.GitShas;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jspecify.annotations.Nullable;

public class GitRefValidator implements ConstraintValidator<GitRef, String> {

    @Override
    public boolean isValid(@Nullable String value, ConstraintValidatorContext context) {
        if (!GitShas.isCommitId(value)) {
            return true;
        }
        ValidateUtils.reportViolation(context,
                "Invalid git ref: a commit ID is not a ref; provide a branch or tag instead");
        return false;
    }
}
