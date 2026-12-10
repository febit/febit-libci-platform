/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jspecify.annotations.Nullable;

public class GitCommitShaValidator implements ConstraintValidator<GitCommitSha, String> {

    private int[] lengths;

    @Override
    public void initialize(GitCommitSha anno) {
        this.lengths = anno.lengths();
    }

    @Override
    public boolean isValid(@Nullable String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        var violation = ValidateUtils.verifyGitCommitSha(value, lengths);
        if (violation.isPresent()) {
            ValidateUtils.reportViolation(context, violation.get());
            return false;
        }
        return true;
    }
}
