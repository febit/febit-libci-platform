/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git;

import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.git.event.GitEventDecision;

import static org.assertj.core.api.Assertions.assertThat;

class GitEventDecisionTest {

    @TableTest("""
            Scenario       | value          | expectDecision   | expectFailure
            ok             | ok             | OK             | false
            ok upper case  | OK             | OK             | false
            disabled       | disabled       | DISABLED       | false
            ignored        | ignored        | IGNORED        | false
            filtered       | filtered       | FILTERED       | false
            token stale    | token-stale    | TOKEN_STALE    | true
            bound mismatch | bound-mismatch | BOUND_MISMATCH | true
            invalid        | invalid        | INVALID        | true
            failed         | failed         | FAILED         | true
            unknown        | nope           |                |
            null input     |                |                |
            """)
    void resolvesByWireValue(String value, GitEventDecision expectDecision, Boolean expectFailure) {
        var decision = GitEventDecision.of(value);
        assertThat(decision).as("of(%s)", value).isEqualTo(expectDecision);
        if (expectDecision != null) {
            assertThat(decision.failure()).as("failure of %s", decision).isEqualTo(expectFailure);
            assertThat(decision.value()).as("value of %s", decision).isEqualToIgnoringCase(value);
        }
    }
}
