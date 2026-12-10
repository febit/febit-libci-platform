/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.job;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;

import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.jmodel.table.TJob;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(JobSearchOrderMapping.class)
public class JobAdminFilter implements SearchForm {

    @Nullable
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    @Keyword(value = TJob.Columns.NAME, ignoreCase = true)
    private String q;

    @Nullable
    @EcmaSafeId
    @Equals(TJob.Columns.PROJECT_ID)
    private Long projectId;

    @Nullable
    @EcmaSafeId
    @Equals(TJob.Columns.GIT_REPO_ID)
    private Long gitRepoId;

    @Nullable
    @EcmaSafeId
    @Equals(TJob.Columns.PIPELINE_ID)
    private Long pipelineId;

    @Nullable
    @EcmaSafeId
    @Equals(TJob.Columns.PIPELINE_PLAN_ID)
    private Long pipelinePlanId;

    @Nullable
    @EcmaSafeId
    @Equals(TJob.Columns.JOB_PLAN_ID)
    private Long jobPlanId;

    @Nullable
    @LessThan(TJob.Columns.ID)
    private Long beforeId;

    @Nullable
    @GreaterThan(TJob.Columns.ID)
    private Long afterId;

    @Nullable
    @GreaterThan(TJob.Columns.CREATED_AT)
    private Instant createdAfter;

    @Nullable
    @LessThan(TJob.Columns.CREATED_AT)
    private Instant createdBefore;
}
