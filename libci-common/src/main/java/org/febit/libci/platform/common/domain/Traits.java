/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain;

import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

@UtilityClass
public class Traits {

    public static Pipeline of(PipelinePO po) {
        return new Pipeline(
                po.getId(),
                po.getProjectId(),
                po.getIid()
        );
    }

    public static JobAttempt of(JobAttemptPO po) {
        return new JobAttempt(
                po.getId(),
                po.getPipelineId(),
                po.getJobId(),
                po.getAttempt()
        );
    }

    public static PipelinePlan of(PipelinePlanPO po) {
        return new PipelinePlan(
                po.getId(),
                po.getGitRepoId(),
                po.getRef(),
                po.getEventId()
        );
    }

    public static Job of(JobPlanPO po) {
        return new Job(
                po.getId(),
                po.getIid(),
                po.getPipelinePlanId(),
                po.getMatrixIid(),
                po.getSlug()
        );
    }

    public record PipelinePlan(
            Long id,
            Long gitRepoId,
            String ref,
            @Nullable String eventId
    ) {
    }

    public record Job(
            Long id,
            Integer iid,
            Long pipelinePlanId,
            Integer matrixIid,
            String slug
    ) {
    }

    public record Pipeline(
            Long id,
            Long projectId,
            Integer iid
    ) {
    }

    public record JobAttempt(
            UUID id,
            Long pipelineId,
            Long jobId,
            Integer attempt
    ) {
    }

}
