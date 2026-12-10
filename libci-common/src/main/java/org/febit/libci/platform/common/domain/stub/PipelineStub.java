/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.stub;

import org.febit.libci.platform.jmodel.po.PipelinePO;

public record PipelineStub(long pipelineId) {

    public static PipelineStub of(long pipelineId) {
        return new PipelineStub(pipelineId);
    }

    public static PipelineStub of(PipelinePO po) {
        return new PipelineStub(po.getId());
    }

    public static PipelineStub of(StageStub stage) {
        return new PipelineStub(stage.pipelineId());
    }

    public static PipelineStub of(JobAttemptStub attempt) {
        return new PipelineStub(attempt.pipelineId());
    }

    public static PipelineStub of(JobStub job) {
        return new PipelineStub(job.pipelineId());
    }
}
