/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitlab;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.domain.git.event.MergeRequestState;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GitLabWebhookEnumsTest {

    @Test
    void mergeRequestActionsUseOfficialWireValues() {
        assertEquals(GitLabMergeRequestAction.OPEN, GitLabMergeRequestAction.from("open"));
        assertEquals(GitLabMergeRequestAction.UPDATE, GitLabMergeRequestAction.from("update"));
        assertEquals(GitLabMergeRequestAction.MERGE, GitLabMergeRequestAction.from("merge"));
        assertEquals(GitLabMergeRequestAction.REOPEN, GitLabMergeRequestAction.from("reopen"));
        assertEquals(GitLabMergeRequestAction.UNKNOWN, GitLabMergeRequestAction.from("created"));

        assertEquals(GitEventKind.MERGE_REQUEST_OPENED, GitLabMergeRequestAction.OPEN.toEventKind());
        assertEquals(GitEventKind.MERGE_REQUEST_UPDATED, GitLabMergeRequestAction.UPDATE.toEventKind());
        assertEquals(GitEventKind.MERGE_REQUEST_MERGED, GitLabMergeRequestAction.MERGE.toEventKind());
        assertNull(GitLabMergeRequestAction.REOPEN.toEventKind());
        assertNull(GitLabMergeRequestAction.APPROVED.toEventKind());
    }

    @Test
    void mergeRequestStatesMapToCommonStates() {
        assertEquals(GitLabMergeRequestState.OPENED, GitLabMergeRequestState.from("opened"));
        assertEquals(GitLabMergeRequestState.CLOSED, GitLabMergeRequestState.from("closed"));
        assertEquals(GitLabMergeRequestState.MERGED, GitLabMergeRequestState.from("merged"));

        assertEquals(MergeRequestState.OPEN, GitLabMergeRequestState.OPENED.toMergeRequestState());
        assertEquals(MergeRequestState.CLOSED, GitLabMergeRequestState.CLOSED.toMergeRequestState());
        assertEquals(MergeRequestState.MERGED, GitLabMergeRequestState.MERGED.toMergeRequestState());
        assertNull(GitLabMergeRequestState.UNKNOWN.toMergeRequestState());
    }

    @Test
    void noteableTypesAcceptPayloadAndDocSpellings() {
        assertEquals(GitLabNoteableType.MERGE_REQUEST, GitLabNoteableType.from("MergeRequest"));
        assertEquals(GitLabNoteableType.MERGE_REQUEST, GitLabNoteableType.from("merge_request"));
        assertEquals(GitLabNoteableType.COMMIT, GitLabNoteableType.from("Commit"));
        assertEquals(GitLabNoteableType.ISSUE, GitLabNoteableType.from("Issue"));
        assertEquals(GitLabNoteableType.SNIPPET, GitLabNoteableType.from("Snippet"));
        assertEquals(GitLabNoteableType.UNKNOWN, GitLabNoteableType.from("PullRequest"));
    }
}
