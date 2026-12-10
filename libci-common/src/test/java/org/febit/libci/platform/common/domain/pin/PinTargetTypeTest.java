/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.pin;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class PinTargetTypeTest {

    private static final Long REPO_ID = 9101L;

    @TableTest("""
            Scenario      | key       | expectType | expectUrlSegment
            project name  | PROJECT   | PROJECT    | projects
            project url   | projects  | PROJECT    | projects
            git repo name | GIT_REPO  | GIT_REPO   | git-repos
            git repo url  | git-repos | GIT_REPO   | git-repos
            unknown       | nope      |            |
            """)
    void resolvesByKeyAndUrlSegment(String key, PinTargetType expectType, String expectUrlSegment) {
        var type = PinTargetType.creator(key);
        assertThat(type).as("creator(%s)", key).isEqualTo(expectType);
        if (expectType != null) {
            assertThat(type.getUrlSegment()).as("urlSegment of %s", type).isEqualTo(expectUrlSegment);
        }
    }

    @Test
    void convertsProjectIds() {
        assertThat(PinTargetType.PROJECT.<List<Long>>convert(List.of(1, 2)))
                .containsExactly(1L, 2L);
    }

    @Test
    void convertsGitRepoIds() {
        assertThat(PinTargetType.GIT_REPO.<List<Long>>convert(List.of(REPO_ID.toString())))
                .containsExactly(REPO_ID);
    }

    @Test
    void nullConvertsToNull() {
        assertNull(PinTargetType.PROJECT.<List<Long>>convert(null));
    }
}
