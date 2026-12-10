/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.stub;

import org.febit.libci.platform.common.domain.job.JobAttemptTrait;

public record JobStub(
        long pipelineId,
        int stageIid,
        @lombok.With int jobIid
) {

    public static JobStub of(JobAttemptTrait je) {
        return JobStub.of(
                je.getPipelineId(),
                je.getStageIid(),
                je.getJobIid()
        );
    }

    public static JobStub of(long pipelineId, int stageIid, int jobIid) {
        return new JobStub(pipelineId, stageIid, jobIid);
    }

    public static JobStub of(JobAttemptStub attempt) {
        return new JobStub(
                attempt.pipelineId(),
                attempt.stageIid(),
                attempt.jobIid()
        );
    }

    public PipelineStub pipeline() {
        return PipelineStub.of(this);
    }

    public StageStub stage() {
        return StageStub.of(this);
    }
}
