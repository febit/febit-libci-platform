/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;

class GiteaEventKindTest {

    @TableTest("""
        Scenario                           | input                       | expectKind
        known push                         | push                        | PUSH
        known create                       | create                      | CREATE
        known delete                       | delete                      | DELETE
        known release                      | release                     | RELEASE
        known ping                         | ping                        | PING
        resolves by constant name          | PUSH                        | PUSH
        pull request assign                | pull_request_assign         | PULL_REQUEST
        pull request review                | pull_request_review         | PULL_REQUEST
        pull request review comment        | pull_request_review_comment | PULL_REQUEST
        unrecognized falls back to UNKNOWN | nope                        | UNKNOWN
        null falls back to UNKNOWN         |                             | UNKNOWN
        """)
    void resolvesKind(String input, GiteaEventKind expectKind) {
        assertThat(GiteaEventKind.from(input))
                .as("from(%s)", input)
                .isEqualTo(expectKind);
    }
}
