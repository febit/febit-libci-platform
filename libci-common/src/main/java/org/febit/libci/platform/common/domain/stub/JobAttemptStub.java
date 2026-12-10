/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.stub;

import org.febit.libci.platform.common.domain.job.JobAttemptTrait;

public record JobAttemptStub(
        long pipelineId,
        int stageIid,
        int jobIid,
        @lombok.With int attempt
) {

    public static JobAttemptStub of(JobAttemptTrait trait) {
        return new JobAttemptStub(
                trait.getPipelineId(),
                trait.getStageIid(),
                trait.getJobIid(),
                trait.getAttempt()
        );
    }

    public static JobAttemptStub of(JobStub job, int attempt) {
        return new JobAttemptStub(
                job.pipelineId(),
                job.stageIid(),
                job.jobIid(),
                attempt
        );
    }

    public PipelineStub pipeline() {
        return PipelineStub.of(this);
    }

    public StageStub stage() {
        return StageStub.of(this);
    }

    public JobStub job() {
        return JobStub.of(this);
    }
}
