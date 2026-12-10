/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import static org.assertj.core.api.Assertions.assertThat;

class GitInstanceAdminInputValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void blankUsernameIsAllowedWhenReplacingAdminCredentialOnly() {
        var input = new GitInstanceAdminInput();
        input.setUsername(" ");

        assertThat(validator.validate(input)).isEmpty();
    }

    @Test
    void blankUsernameIsRejectedWhenCreatingAdminCredential() {
        var input = new GitInstanceAdminCreateInput();
        input.setUsername(" ");

        assertThat(validator.validate(input))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("username");
    }
}
