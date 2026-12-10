/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.git;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.jspecify.annotations.Nullable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GitRepoPathsTest {

    @Nested
    class Normalize {

        @TableTest("""
                Scenario     | path          | expect
                bare         | group/repo    | group/repo
                leading      | /group/repo   | group/repo
                trailing     | group/repo/   | group/repo
                both         | /group/repo/  | group/repo
                deep         | /group/sub/r/ | group/sub/r
                only slashes | //            | ""
                """)
        void trimsTheSurroundingSlashes(String path, String expect) {
            assertEquals(expect, GitRepoPaths.normalize(path));
        }
    }

    @Nested
    class IsSame {

        @TableTest("""
                Scenario      | left        | right       | isSame
                identical     | group/repo  | group/repo  | true
                case          | Group/Repo  | group/repo  | true
                outer slashes | /group/repo/ | group/repo | true
                other repo    | group/other | group/repo  | false
                sub path      | group/repo  | group/repo/a | false
                empty payload | group/repo  |             | false
                empty bound   |             | group/repo  | false
                """)
        void comparesPathsIgnoringCaseAndOuterSlashes(
                @Nullable String left, @Nullable String right, boolean isSame) {
            assertEquals(isSame, GitRepoPaths.isSame(left, right), "left=%s right=%s".formatted(left, right));
        }

        @Test
        void neverMatchesTwoMissingPaths() {
            assertFalse(GitRepoPaths.isSame(null, null));
            assertTrue(GitRepoPaths.isSame("/group/repo", "GROUP/repo/"));
        }
    }
}
