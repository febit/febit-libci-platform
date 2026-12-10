/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

class SubjectKindTest {

    @TableTest("""
            Scenario   | value  | expectKind
            name       | RUNNER | RUNNER
            lower case | runner | RUNNER
            runner job name | RUNNER_JOB | RUNNER_JOB
            runner job lower | runner_job | RUNNER_JOB
            user name | USER  | USER
            bot name   | BOT    | BOT
            internal name | INTERNAL  | INTERNAL
            webhook name | GIT_WEBHOOK | GIT_WEBHOOK
            """)
    void resolvesByNameOrLowerCase(String value, SubjectKind expectKind) {
        assertThat(SubjectKind.of(value)).as("of(%s)", value).isEqualTo(expectKind);
    }

    @Test
    void rejectsUnknownValue() {
        assertThatThrownBy(() -> SubjectKind.of("ghost"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ghost");
    }

    @TableTest("""
            Scenario      | kind   | isRunnerJob | isRunner | isUser | isBot | isAccount
            user         | USER  | false       | false    | true    | false | true
            bot           | BOT    | false       | false    | false   | true  | true
            runner job    | RUNNER_JOB | true    | false    | false   | false | false
            runner        | RUNNER | false       | true     | false   | false | false
            internal       | INTERNAL  | false     | false    | false   | false | false
            webhook       | GIT_WEBHOOK | false    | false    | false   | false | false
            external      | EXTERNAL | false       | false    | false   | false | false
            """)
    void reportsFlags(SubjectKind kind, boolean isRunnerJob, boolean isRunner,
                      boolean isUser, boolean isBot, boolean isAccount) {
        assertThat(kind.isRunnerJob()).as("isRunnerJob(%s)", kind).isEqualTo(isRunnerJob);
        assertThat(kind.isRunner()).as("isRunner(%s)", kind).isEqualTo(isRunner);
        assertThat(kind.isUser()).as("isUser(%s)", kind).isEqualTo(isUser);
        assertThat(kind.isBot()).as("isBot(%s)", kind).isEqualTo(isBot);
        assertThat(kind.isAccount()).as("isAccount(%s)", kind).isEqualTo(isAccount);
    }

    @Test
    void resolvesEveryValueByNameAndLowerCase() {
        for (var kind : SubjectKind.values()) {
            assertSame(kind, SubjectKind.of(kind.name()));
            assertSame(kind, SubjectKind.of(kind.name().toLowerCase()));
        }
    }
}
