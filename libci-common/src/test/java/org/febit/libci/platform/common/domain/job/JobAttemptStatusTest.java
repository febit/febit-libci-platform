/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.job;

import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A new enum value requires a new row here.
 */
class JobAttemptStatusTest {

    @TableTest("""
            Scenario  | status    | expectTerminal | expectSkippable | expectCancelable
            created   | CREATED   | false          | true            | true
            manual    | MANUAL    | false          | true            | true
            pending   | PENDING   | false          | true            | true
            preparing | PREPARING | false          | true            | true
            scheduled | SCHEDULED | false          | true            | true
            delayed   | DELAYED   | false          | true            | true
            running   | RUNNING   | false          | false           | true
            canceling | CANCELING | false          | false           | false
            skipped   | SKIPPED   | true           | false           | false
            canceled  | CANCELED  | true           | false           | false
            failed    | FAILED    | true           | false           | false
            success   | SUCCESS   | true           | false           | false
            """)
    void classifies(JobAttemptStatus status, boolean expectTerminal,
                    boolean expectSkippable, boolean expectCancelable) {
        assertThat(status.isTerminal()).as("isTerminal(%s)", status).isEqualTo(expectTerminal);
        assertThat(status.isSkippable()).as("isSkippable(%s)", status).isEqualTo(expectSkippable);
        assertThat(status.isCancelable()).as("isCancelable(%s)", status).isEqualTo(expectCancelable);
    }

    @TableTest("""
            Scenario  | status    | expectValue
            created   | CREATED   | created
            manual    | MANUAL    | manual
            pending   | PENDING   | pending
            preparing | PREPARING | preparing
            scheduled | SCHEDULED | scheduled
            delayed   | DELAYED   | delayed
            running   | RUNNING   | running
            canceling | CANCELING | canceling
            skipped   | SKIPPED   | skipped
            canceled  | CANCELED  | canceled
            failed    | FAILED    | failed
            success   | SUCCESS   | success
            """)
    void reportsWireValue(JobAttemptStatus status, String expectValue) {
        assertThat(status.getValue()).as("value of %s", status).isEqualTo(expectValue);
    }
}
