/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CdcConstTest {

    @Test
    void fanoutSuffixes() {
        assertThat(CdcConst.Exchanges.pipelineFanout("ex")).isEqualTo("ex.pipelines");
        assertThat(CdcConst.Exchanges.stageFanout("ex")).isEqualTo("ex.stages");
        assertThat(CdcConst.Exchanges.jobFanout("ex")).isEqualTo("ex.jobs");
    }

    @Test
    void queueNames() {
        assertThat(CdcConst.Queues.scheduledJobs("base", "i1")).isEqualTo("base.scheduled.i1");
        assertThat(CdcConst.Queues.realtime("base", "i1")).isEqualTo("base.realtime.i1");
    }
}
