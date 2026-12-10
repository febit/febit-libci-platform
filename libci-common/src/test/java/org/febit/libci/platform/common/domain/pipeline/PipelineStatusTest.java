/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.pipeline;

import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;

class PipelineStatusTest {

    @TableTest("""
            Scenario        | status          | expectTerminal | expectValue
            created         | CREATED         | false          | created
            running         | RUNNING         | false          | running
            retry resetting | RETRY_RESETTING | false          | retry_resetting
            canceling       | CANCELING       | false          | canceling
            success         | SUCCESS         | true           | success
            failed          | FAILED          | true           | failed
            canceled        | CANCELED        | true           | canceled
            """)
    void reportsTerminal(PipelineStatus status, boolean expectTerminal, String expectValue) {
        assertThat(status.isTerminal()).as("isTerminal(%s)", status).isEqualTo(expectTerminal);
        assertThat(status.getValue()).as("value of %s", status).isEqualTo(expectValue);
    }
}
