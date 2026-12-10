/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.stub;

public record StageStub(
        long pipelineId,
        @lombok.With int stageIid
) {

    public static StageStub of(JobAttemptStub jobAttempt) {
        return new StageStub(jobAttempt.pipelineId(), jobAttempt.stageIid());
    }

    public static StageStub of(PipelineStub pipe, int stageIid) {
        return new StageStub(pipe.pipelineId(), stageIid);
    }

    public static StageStub of(JobStub job) {
        return new StageStub(job.pipelineId(), job.stageIid());
    }

    public StageStub toNext() {
        return withStageIid(stageIid + 1);
    }

    public StageStub toPrev() {
        return withStageIid(stageIid - 1);
    }
}
