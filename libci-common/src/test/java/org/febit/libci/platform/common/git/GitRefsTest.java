/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.git;

import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.git.GitRefKind;

import static org.assertj.core.api.Assertions.assertThat;

class GitRefsTest {

    @TableTest("""
            Scenario                       | input           | expectRef
            short name gets heads prefix   | main            | refs/heads/main
            qualified heads passes through | refs/heads/main | refs/heads/main
            qualified tags passes through  | refs/tags/v1    | refs/tags/v1
            """)
    void fullBranchRef(String input, String expectRef) {
        assertThat(GitRefs.fullBranchRef(input))
                .as("input=%s", input)
                .isEqualTo(expectRef);
    }

    @TableTest("""
            Scenario                       | input           | expectRef
            short name gets tags prefix    | v1              | refs/tags/v1
            qualified tags passes through  | refs/tags/v1    | refs/tags/v1
            qualified heads passes through | refs/heads/main | refs/heads/main
            """)
    void fullTagRef(String input, String expectRef) {
        assertThat(GitRefs.fullTagRef(input))
                .as("input=%s", input)
                .isEqualTo(expectRef);
    }

    @TableTest("""
            Scenario                      | input                    | expectName
            strips heads prefix           | refs/heads/main          | main
            strips tags prefix            | refs/tags/v1             | v1
            not heads/tags passes through | main                     | main
            remotes passes through        | refs/remotes/origin/main | refs/remotes/origin/main
            """)
    void shortName(String input, String expectName) {
        assertThat(GitRefs.shortName(input))
                .as("input=%s", input)
                .isEqualTo(expectName);
    }

    @TableTest("""
            Scenario             | input                    | expectKind | expectTag
            heads is branch      | refs/heads/main          | BRANCH     | false
            tags is tag          | refs/tags/v1             | TAG        | true
            short name unknown   | main                     |            | false
            remotes unknown      | refs/remotes/origin/main |            | false
            """)
    void kindOf(String input, GitRefKind expectKind, boolean expectTag) {
        assertThat(GitRefs.kindOf(input))
                .as("kind of %s", input)
                .isEqualTo(expectKind);
        assertThat(GitRefs.isTagRef(input))
                .as("is tag ref %s", input)
                .isEqualTo(expectTag);
    }
}
