/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.job;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;
import org.jooq.Condition;
import org.jooq.DSLContext;

import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.console.repository.dao.Sql;
import org.febit.libci.platform.jmodel.table.TJob;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.constraints.Positive;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(JobSearchOrderMapping.class)
public class JobFilter implements SearchForm {

    @Nullable
    @EcmaSafeId
    @Equals(TJob.Columns.PROJECT_ID)
    private Long projectId;

    @Nullable
    @EcmaSafeId
    @Equals(TJob.Columns.GIT_REPO_ID)
    private Long gitRepoId;

    @Nullable
    @In(TJob.Columns.GIT_REPO_ID)
    private List<@EcmaSafeId Long> gitRepoIds;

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
    @Positive
    @Equals(TJob.Columns.IID)
    private Integer iid;

    @Nullable
    @EcmaSafeId
    @LessThan(TJob.Columns.ID)
    private Long beforeId;

    @Nullable
    @EcmaSafeId
    @GreaterThan(TJob.Columns.ID)
    private Long afterId;

    @Nullable
    @Hidden
    private Long accessBy;

    @Override
    public void apply(DSLContext dsl, Consumer<Condition> consumer) {
        if (accessBy == null) {
            return;
        }
        consumer.accept(Sql.hasProjectAccess(dsl, TJob.JOB.PROJECT_ID, accessBy));
    }
}
