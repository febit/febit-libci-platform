/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.workflow.contract.state.JobState;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ClaimedJobTest {

    private static JobState someState() {
        return JobState.builder()
                .jobId(1L).stageIid(1).jobIid(1).attempt(1)
                .status(JobAttemptStatus.SCHEDULED).retryMax(0)
                .dependencies(List.of()).dependents(List.of())
                .when(RunWhen.ON_SUCCESS).initiatedAt(Instant.EPOCH).build();
    }

    @Test
    void claimedCarriesStubAndState() {
        var stub = JobStub.of(1L, 1, 1);
        var state = someState();

        var claimed = new ClaimedJob<>(stub, state, 11L);
        assertThat(claimed.key()).isEqualTo(stub);
        assertThat(claimed.state()).isEqualTo(state);
        assertThat(claimed.version()).isEqualTo(11L);

        var vo = JobClaimVO.of(claimed).job();
        assertThat(vo.getPipelineId()).isEqualTo(1L);
        assertThat(vo.getStageIid()).isEqualTo(1);
        assertThat(vo.getIid()).isEqualTo(1);
        assertThat(vo.getAttempt()).isEqualTo(1);
        assertThat(vo.getStatus()).isEqualTo(JobAttemptStatus.SCHEDULED);
        assertThat(vo.getRevision()).isEqualTo(11L);
    }
}
