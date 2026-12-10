/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.security;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.validation.SecretNotBlank;
import org.febit.libci.platform.common.validation.SecretSize;

import jakarta.validation.Validation;
import org.jspecify.annotations.Nullable;

import static org.assertj.core.api.Assertions.assertThat;

class SecretStringValidationTest {

    static class Form {
        @SecretNotBlank
        @Nullable SecretString required;

        @SecretSize(max = 3)
        @Nullable SecretString optional;
    }

    private static long violations(Form form) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            return factory.getValidator().validate(form).size();
        }
    }

    private static String message(Form form) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            return factory.getValidator().validate(form).iterator().next().getMessage();
        }
    }

    @Test
    void notBlank() {
        assertThat(violations(form(null, null))).isEqualTo(1);
        assertThat(violations(form("", null))).isEqualTo(1);
        assertThat(violations(form(" ", null))).isEqualTo(1);
        assertThat(violations(form("x", null))).isZero();
    }

    @Test
    void sizeAllowsNull() {
        assertThat(violations(form("x", null))).isZero();
        assertThat(violations(form("x", SecretString.of("abc")))).isZero();
        assertThat(violations(form("x", SecretString.of("abcd")))).isEqualTo(1);
        assertThat(message(form("x", SecretString.of("abcd"))))
                .isEqualTo("size must be between 0 and 3");
    }

    private static Form form(@Nullable String required, @Nullable SecretString optional) {
        var form = new Form();
        form.required = required == null ? null : SecretString.of(required);
        form.optional = optional;
        return form;
    }
}
