/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.engine.predefined.Predefined;
import org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class VarsTest {

    private static final String SHA = "0123456789abcdef0123456789abcdef01234567";

    @TableTest("""
            Scenario         | input                                                            | expectCommitId
            40 zeros         | 0000000000000000000000000000000000000000                         | true
            40 hex           | 0123456789abcdef0123456789abcdef01234567                         | true
            64 hex sha256    | 0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef | true
            64 hex uppercase | 0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF | true
            branch name      | main                                                             | false
            short            | abc                                                              | false
            empty            | ""                                                               | false
            non-hex 40 chars | zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz                         | false
            39 chars         | 000000000000000000000000000000000000000                          | false
            63 chars         | 0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcde  | false
            """)
    void isCommitId(String input, boolean expectCommitId) {
        assertThat(Vars.isCommitId(input)).as("input=%s", input).isEqualTo(expectCommitId);
    }

    @TableTest("""
            Scenario | input  | expectNull
            id       | evt-1  | false
            blank    | "   "  | true
            empty    | ""     | true
            """)
    void traceId_treatsBlankAsAbsent(String input, boolean expectNull) {
        var vars = Vars.initial();
        LibciExtraPredefined.LIBCI_EVENT_ID.set(vars, input);

        if (expectNull) {
            assertThat(Vars.traceId(vars)).isNull();
        } else {
            assertThat(Vars.traceId(vars)).isEqualTo("evt-1");
        }
    }

    @Test
    void injectRef_branch() {
        var vars = Vars.initial();
        Vars.injectRef(vars, "refs/heads/main");
        assertEquals("main", Predefined.CI_COMMIT_BRANCH.get(vars));
        assertEquals("refs/heads/main", Predefined.CI_COMMIT_REF_NAME.get(vars));
        assertNull(Predefined.CI_COMMIT_TAG.get(vars));
    }

    @Test
    void injectRef_tag() {
        var vars = Vars.initial();
        Vars.injectRef(vars, "refs/tags/v1.0");
        assertEquals("v1.0", Predefined.CI_COMMIT_TAG.get(vars));
        assertNull(Predefined.CI_COMMIT_BRANCH.get(vars));
    }

    @Test
    void injectRef_commitSha() {
        var vars = Vars.initial();
        Vars.injectRef(vars, SHA);
        assertEquals(SHA, Predefined.CI_COMMIT_SHA.get(vars));
        assertEquals(SHA.substring(0, 8), Predefined.CI_COMMIT_SHORT_SHA.get(vars));
        assertNull(Predefined.CI_COMMIT_BRANCH.get(vars));
    }

    @Test
    void injectRef_blank_noChange() {
        var vars = Vars.initial();
        var before = Predefined.CI_COMMIT_REF_NAME.get(vars);
        Vars.injectRef(vars, "   ");
        assertEquals(before, Predefined.CI_COMMIT_REF_NAME.get(vars));
    }

    @Test
    void injectRefKind_branch() {
        var vars = Vars.initial();
        Vars.injectRefKind(vars, "refs/heads/dev");
        assertEquals("dev", Predefined.CI_COMMIT_BRANCH.get(vars));
        assertNull(Predefined.CI_COMMIT_TAG.get(vars));
    }

    @Test
    void injectRefKind_tagClearsBranch() {
        var vars = Vars.initial();
        Vars.injectRefKind(vars, "refs/tags/v2");
        assertEquals("v2", Predefined.CI_COMMIT_TAG.get(vars));
        assertThat(Predefined.CI_COMMIT_BRANCH.get(vars)).isEmpty();
    }

    @Test
    void injectRefKind_commitShaClearsBranch() {
        var vars = Vars.initial();
        Vars.injectRefKind(vars, SHA);
        assertThat(Predefined.CI_COMMIT_BRANCH.get(vars)).isEmpty();
    }
}
