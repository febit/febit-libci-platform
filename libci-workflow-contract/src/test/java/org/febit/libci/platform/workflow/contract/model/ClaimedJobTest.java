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

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClaimedJobTest {

    private static JobState someState() {
        return JobState.builder()
                .jobId(1L).stageIid(1).jobIid(1).attempt(1)
                .status(JobAttemptStatus.SCHEDULED).retryMax(0)
                .dependencies(List.of()).dependents(List.of())
                .when(RunWhen.ON_SUCCESS).initiatedAt(Instant.EPOCH).build();
    }

    @Test
    void claimedCarriesStubAndStateVO() {
        var stub = JobStub.of(1L, 1, 1);
        var state = someState();

        var claimed = ClaimedJob.of(stub, state, 11L);
        assertEquals(1L, claimed.state().getPipelineId().longValue());
        assertEquals(1, claimed.state().getStageIid().intValue());
        assertEquals(1, claimed.state().getIid().intValue());
        assertEquals(1, claimed.state().getAttempt());
        assertEquals(JobAttemptStatus.SCHEDULED, claimed.state().getStatus());
        assertEquals(11L, claimed.state().getRevision().longValue());
    }
}
