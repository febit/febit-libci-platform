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

class JobClaimVOTest {

    @Test
    void ofMapsClaimedDomainResultToVO() {
        var stub = JobStub.of(1L, 1, 1);
        var state = JobState.builder()
                .jobId(1L).stageIid(1).jobIid(1).attempt(1)
                .status(JobAttemptStatus.SCHEDULED).retryMax(0)
                .dependencies(List.of()).dependents(List.of())
                .when(RunWhen.ON_SUCCESS).initiatedAt(Instant.EPOCH).build();

        var vo = JobClaimVO.of(new ClaimedJob<>(stub, state, 11L));

        assertThat(vo.job().getJobId()).isEqualTo(1L);
        assertThat(vo.job().getStatus()).isEqualTo(JobAttemptStatus.SCHEDULED);
        assertThat(vo.job().getRevision()).isEqualTo(11L);
        assertThat(vo.rejected()).isNull();
    }

    @Test
    void ofMapsRejected() {
        var rejected = JobClaimResult.Rejected.NOT_FOUND;
        var vo = JobClaimVO.of(rejected);
        assertThat(vo.rejected()).isEqualTo(rejected);
        assertThat(vo.job()).isNull();
    }
}
