/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.git.event.MergeRequestState;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GiteaPullRequestTest {

    private static GiteaPullRequest pr(@Nullable Boolean merged, @Nullable Instant mergedAt, @Nullable String state) {
        return GiteaPullRequest.builder()
                .id(11L)
                .number(3L)
                .merged(merged)
                .mergeable(true)
                .draft(false)
                .isLocked(false)
                .comments(0L)
                .mergedAt(mergedAt)
                .state(state)
                .build();
    }

    @TableTest("""
        Scenario             | merged | state  | expectState
        open                 | false  | open   | OPEN
        closed               | false  | closed | CLOSED
        merged flag          | true   | closed | MERGED
        merged without state | true   |        | MERGED
        state absent         | false  |        |
        unknown state        | false  | locked |
        """)
    void mapsStateFromTheMergedFlagAndTheStateString(
            boolean merged, @Nullable String state, @Nullable MergeRequestState expectState) {
        assertThat(pr(merged, null, state).toMergeRequestState())
                .as("merged=%s state=%s", merged, state)
                .isEqualTo(expectState);
    }

    /**
     * Gitea answers merged PRs with {@code state=closed} plus a merge timestamp: the timestamp alone means merged.
     */
    @Test
    void mergedAtAloneMarksItMerged() {
        var pr = pr(false, Instant.parse("2026-09-17T00:00:00Z"), "closed");

        assertTrue(pr.isMerged());
        assertThat(pr.toMergeRequestState()).isEqualTo(MergeRequestState.MERGED);
    }

    @Test
    void neitherSignalMeansUnmerged() {
        var pr = pr(false, null, "open");

        assertFalse(pr.isMerged());
    }

    /**
     * A missing flag must not read as merged.
     */
    @Test
    void absentMergedFlagIsNotMerged() {
        var pr = pr(null, null, "open");

        assertFalse(pr.isMerged());
    }
}
