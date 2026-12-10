/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import org.tabletest.junit.TableTest;

import jakarta.validation.ConstraintValidatorContext;

import static org.assertj.core.api.Assertions.assertThat;

class GitRefValidatorTest {

    private final GitRefValidator validator = new GitRefValidator();
    private final ConstraintValidatorContext context = StubValidatorContext.create();

    @TableTest("""
            Scenario        | input                                                    | expectValid
            null is valid   |                                                          | true
            branch passes   | main                                                     | true
            qualified passes | refs/heads/main                                         | true
            tag passes      | refs/tags/v1.2.3                                         | true
            sha1 rejected   | 0123456789abcdef0123456789abcdef01234567                 | false
            sha256 rejected | 0123456789abcdef0123456789abcdef01234567ef0123456789abcdef012345 | false
            """)
    void isValid(String input, boolean expectValid) {
        assertThat(validator.isValid(input, context)).as("input=%s", input).isEqualTo(expectValid);
    }
}
