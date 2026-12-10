/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import org.springframework.core.env.Environment;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Set;

public class HttpUrlValidator implements ConstraintValidator<HttpUrl, String> {

    private static final Set<String> DEVELOPMENT_PROFILES = Set.of("local-dev", "quickstart");

    private final Environment environment;

    public HttpUrlValidator(Environment environment) {
        this.environment = environment;
    }

    @Override
    public boolean isValid(@Nullable String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            return true;
        }
        var allowLoopback = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(DEVELOPMENT_PROFILES::contains);
        var violation = ValidateUtils.verifyHttpUrl(value, allowLoopback);
        if (violation.isPresent()) {
            ValidateUtils.reportViolation(context, violation.get());
            return false;
        }
        return true;
    }
}
