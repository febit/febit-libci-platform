/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.operation;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.auth.SubjectKind;

import static org.assertj.core.api.Assertions.assertThat;

class ActorTypeTest {

    @TableTest("""
            Scenario   | kind       | expect
            user       | USER       | USER
            bot        | BOT        | BOT
            external   | EXTERNAL   | EXTERNAL
            runner     | RUNNER     | SYSTEM
            runner job | RUNNER_JOB | SYSTEM
            internal    | INTERNAL    | SYSTEM
            git webhook | GIT_WEBHOOK | SYSTEM
            """)
    void of(SubjectKind kind, String expect) {
        assertThat(ActorType.of(kind)).isEqualTo(ActorType.valueOf(expect));
    }

    @Test
    void accounts() {
        assertThat(ActorType.USER.isAccount()).isTrue();
        assertThat(ActorType.BOT.isAccount()).isTrue();
        assertThat(ActorType.EXTERNAL.isAccount()).isFalse();
    }
}
