/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.stub;

import org.febit.libci.engine.model.plan.JobRelation;

public record RelationStub(
        long pipelineId,
        int jobIid,
        int depJobIid
) {

    public static RelationStub of(JobStub job, JobRelation relation) {
        return new RelationStub(
                job.pipelineId(),
                relation.job(),
                relation.dependsOn()
        );
    }
}
