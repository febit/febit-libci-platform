/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import org.tabletest.junit.TableTest;

import jakarta.validation.ConstraintValidatorContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GitCommitShaValidatorTest {

    private final GitCommitShaValidator validator = new GitCommitShaValidator();
    private final ConstraintValidatorContext context = StubValidatorContext.create();

    private GitCommitSha mockAnno(int... lengths) {
        var anno = mock(GitCommitSha.class);
        when(anno.lengths()).thenReturn(lengths);
        return anno;
    }

    @TableTest("""
            Scenario           | input                                                            | expectValid
            null is valid      |                                                                  | true
            sha1 passes        | 0123456789abcdef0123456789abcdef01234567                         | true
            sha256 passes      | 0123456789abcdef0123456789abcdef01234567ef0123456789abcdef012345 | true
            short sha rejected | abcdef0                                                          | false
            non-hex rejected   | 0123456789abcdef0123456789abcdef0123456g                         | false
            """)
    void isValid(String input, boolean expectValid) {
        validator.initialize(mockAnno(40, 64));
        assertThat(validator.isValid(input, context)).as("input=%s", input).isEqualTo(expectValid);
    }
}
