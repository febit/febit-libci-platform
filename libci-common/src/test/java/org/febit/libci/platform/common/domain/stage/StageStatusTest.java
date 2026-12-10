/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.stage;

import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;

class StageStatusTest {

    @TableTest("""
            Scenario  | status    | expectTerminal | expectValue
            waiting   | WAITING   | false          | waiting
            running   | RUNNING   | false          | running
            canceling | CANCELING | false          | canceling
            skipped   | SKIPPED   | true           | skipped
            canceled  | CANCELED  | true           | canceled
            failed    | FAILED    | true           | failed
            success   | SUCCESS   | true           | success
            """)
    void reportsTerminal(StageStatus status, boolean expectTerminal, String expectValue) {
        assertThat(status.isTerminal()).as("isTerminal(%s)", status).isEqualTo(expectTerminal);
        assertThat(status.getValue()).as("value of %s", status).isEqualTo(expectValue);
    }
}
