/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JobClaimVOTest {

    private static JobStateVO state(long jobId) {
        var s = new JobStateVO();
        s.setJobId(jobId);
        return s;
    }

    @Test
    void ofRoundTripsClaimedAndRejected() {
        var s = state(1L);
        var claimed = new ClaimedJob(s);
        var vo = JobClaimVO.of(claimed);
        assertThat(vo.job()).isEqualTo(s);
        assertThat(vo.rejected()).isNull();
        assertThat(vo.toResult()).isEqualTo(claimed);

        var rejected = JobClaimResult.Rejected.NOT_FOUND;
        var voRej = JobClaimVO.of(rejected);
        assertThat(voRej.rejected()).isEqualTo(rejected);
        assertThat(voRej.job()).isNull();
        assertThat(voRej.toResult()).isEqualTo(rejected);
    }

    @Test
    void toResultFallsBackToNotFoundWithoutJob() {
        assertThat(new JobClaimVO(null, null).toResult())
                .isEqualTo(JobClaimResult.Rejected.NOT_FOUND);

        var result = new JobClaimVO(state(2L), null).toResult();
        assertThat(result).isInstanceOf(ClaimedJob.class);
        assertThat(((ClaimedJob) result).state().getJobId()).isEqualTo(2L);
    }
}
