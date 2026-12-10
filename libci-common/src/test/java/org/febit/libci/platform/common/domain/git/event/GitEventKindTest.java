/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git.event;

import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.pipeline.PipelineSource;

import static org.assertj.core.api.Assertions.assertThat;

class GitEventKindTest {

    @TableTest("""
            Scenario                               | action                | expectSource
            push maps to push                      | PUSH                  | PUSH
            tag created maps to push               | TAG_CREATED           | PUSH
            merge request merged maps to push      | MERGE_REQUEST_MERGED  | PUSH
            merge request opened maps to mr event  | MERGE_REQUEST_OPENED  | MERGE_REQUEST_EVENT
            merge request updated maps to mr event | MERGE_REQUEST_UPDATED | MERGE_REQUEST_EVENT
            command maps to chat                   | COMMAND               | CHAT
            tag removed maps to null               | TAG_REMOVED           |
            """)
    void mapsToSource(GitEventKind action, PipelineSource expectSource) {
        assertThat(action.source()).as("source of %s", action).isEqualTo(expectSource);
    }
}
