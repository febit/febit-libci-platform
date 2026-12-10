/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import java.util.Arrays;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class ValidateUtilsTest {

    private static String msg(Optional<String> opt) {
        assertThat(opt).isPresent();
        return opt.get();
    }

    private static int[] lengthsOf(String csv) {
        return Arrays.stream(csv.split(",")).mapToInt(Integer::parseInt).toArray();
    }

    @Nested
    class VerifyLength {

        @TableTest("""
                Scenario      | input | min | max | expectValid | message
                null is empty |       | 1   | 10  | true        |
                too short     | ab    | 3   | 10  | false       | between 3 and 10
                within range  | abc   | 1   | 10  | true        |
                equal min max | ab    | 2   | 2   | true        |
                """)
        void verifyLength(String input, int min, int max, boolean expectValid, String message) {
            var result = ValidateUtils.verifyLength(input, min, max, "field");
            if (expectValid) {
                assertThat(result).as("input=%s min=%s max=%s", input, min, max).isEmpty();
            } else {
                assertThat(msg(result)).as("input=%s min=%s max=%s", input, min, max).contains(message);
            }
        }
    }

    @Nested
    class IsAsciiHex {

        @Test
        void charInput() {
            assertTrue(ValidateUtils.isAsciiHex('a'));
            assertTrue(ValidateUtils.isAsciiHex('F'));
            assertTrue(ValidateUtils.isAsciiHex('0'));
            assertFalse(ValidateUtils.isAsciiHex('g'));
            assertFalse(ValidateUtils.isAsciiHex('-'));
        }

        @TableTest("""
                Scenario           | input    | expectValid
                valid hex string   | deadBEEF | true
                invalid hex string | xyz      | false
                empty string       | ""       | true
                """)
        void stringInput(String input, boolean expectValid) {
            assertThat(ValidateUtils.isAsciiHex(input)).as("input=%s", input).isEqualTo(expectValid);
        }
    }

    @Nested
    class SlugAndId {

        @TableTest("""
                Scenario      | input   | expectValid
                slug or id    | abc-123 | true
                leading dash  | -abc    | false
                trailing dash | abc-    | false
                empty         | ""      | false
                underscore    | a_b     | false
                """)
        void slugOrId(String input, boolean expectValid) {
            assertThat(ValidateUtils.isSlugOrId(input)).as("input=%s", input).isEqualTo(expectValid);
        }

        @TableTest("""
                Scenario                  | input | expectValid
                dash allowed              | a-b-c | true
                underscore rejected       | a_b   | false
                uppercase rejected        | Abc   | false
                consecutive dash rejected | a--b  | false
                trailing dash rejected    | a-    | false
                """)
        void slug(String input, boolean expectValid) {
            assertEquals(expectValid, ValidateUtils.isSlug(input));
        }

        @Test
        void manySegmentsDoNotOverflowStack() {
            var value = "a" + "-a".repeat(20_000);
            assertTrue(ValidateUtils.isSlug(value));
        }

        @TableTest("""
                Scenario         | input | min | max | expectValid | message
                null skipped     |       | 1   | 10  | true        |
                invalid rejected | -bad  | 1   | 10  | false       | Invalid slug or id
                length enforced  | ok    | 3   | 10  | false       | Slug or id length
                """)
        void verifySlugOrId(String input, int min, int max, boolean expectValid, String message) {
            var result = ValidateUtils.verifySlugOrId(input, min, max);
            if (expectValid) {
                assertThat(result).isEmpty();
            } else {
                assertThat(msg(result)).contains(message);
            }
        }
    }

    @Nested
    class VerifyName {

        @Test
        void rejectsTab() {
            assertThat(msg(ValidateUtils.verifyName("a\tb", 64))).contains("line breaks, tabs");
        }

        @TableTest("""
                Scenario           | input    | max | expectValid | message
                null skipped       |          | 64  | true        |
                empty skipped      | ""       | 64  | true        |
                valid hyphen       | prod-app | 64  | true        |
                valid space        | My App   | 64  | true        |
                fullwidth space    | a　b     | 64  | false       | full-width spaces
                consecutive spaces | a  b     | 64  | false       | consecutive spaces
                leading symbol     | .name    | 64  | false       | must start and end with a letter or digit
                length exceeded    | abcdef   | 3   | false       | at most 3
                """)
        void verifyName(String input, int max, boolean expectValid, String message) {
            var result = ValidateUtils.verifyName(input, max);
            if (expectValid) {
                assertThat(result).as("input=%s max=%s", input, max).isEmpty();
            } else {
                assertThat(msg(result)).as("input=%s max=%s", input, max).contains(message);
            }
        }
    }

    @Nested
    class VerifyHex {

        @TableTest("""
                Scenario      | input | expectValid | message
                null skipped  |       | true        |
                empty skipped | ""    | true        |
                valid         | 1aF   | true        |
                invalid       | 1g    | false       | Invalid hex
                """)
        void verifyHex(String input, boolean expectValid, String message) {
            var result = ValidateUtils.verifyHex(input);
            if (expectValid) {
                assertThat(result).as("input=%s", input).isEmpty();
            } else {
                assertThat(msg(result)).as("input=%s", input).contains(message);
            }
        }
    }

    @Nested
    class VerifyGitCommitSha {

        @TableTest("""
                Scenario              | input                                                            | lengths | expectValid | message
                null skipped          |                                                                  | 40,64   | true        |
                empty skipped         | ""                                                               | 40,64   | true        |
                sha1 accepted         | 0123456789abcdef0123456789abcdef01234567                         | 40,64   | true        |
                sha256 accepted       | 0123456789abcdef0123456789abcdef01234567ef0123456789abcdef012345 | 40,64   | true        |
                non hex rejected      | 0123456789abcdef0123456789abcdef0123456g                         | 40,64   | false       | Invalid git commit sha
                wrong length rejected | abcdef0                                                          | 40,64   | false       | one of 40, 64
                single length message | abcdef                                                           | 40      | false       | must be 40
                """)
        void verifyGitCommitSha(String input, String lengths, boolean expectValid, String message) {
            var result = ValidateUtils.verifyGitCommitSha(input, lengthsOf(lengths));
            if (expectValid) {
                assertThat(result).as("input=%s lengths=%s", input, lengths).isEmpty();
            } else {
                assertThat(msg(result)).as("input=%s lengths=%s", input, lengths).contains(message);
            }
        }
    }

    @Nested
    class NamespaceName {

        @TableTest("""
                Scenario                | input      | expectValid
                accepts                 | prod-env_x | true
                leading space rejected  | " env"     | false
                only hyphen rejected    | -          | false
                internal space accepted | a b c      | true
                parentheses rejected    | a(b)       | false
                closing paren rejected  | a)b        | false
                """)
        void isNamespaceName(String input, boolean expectValid) {
            assertThat(ValidateUtils.isNamespaceName(input)).as("input=%s", input).isEqualTo(expectValid);
        }

        @TableTest("""
                Scenario               | input  | min | max | expectValid | message
                null skipped           |        | 2   | 32  | true        |
                valid                  | ok     | 2   | 32  | true        |
                only hyphen rejected   | --     | 2   | 32  | false       | only of hyphens
                leading space rejected | " env" | 2   | 32  | false       | start or end with a space
                """)
        void verifyNamespaceName(String input, int min, int max, boolean expectValid, String message) {
            var result = ValidateUtils.verifyNamespaceName(input, min, max);
            if (expectValid) {
                assertThat(result).isEmpty();
            } else {
                assertThat(msg(result)).contains(message);
            }
        }
    }
}
