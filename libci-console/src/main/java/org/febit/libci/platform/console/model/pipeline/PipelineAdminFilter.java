/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.pipeline;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.jmodel.table.TPipeline;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(PipelineOrderMapping.class)
public class PipelineAdminFilter implements SearchForm {

    @Nullable
    @EcmaSafeId
    @Equals(TPipeline.Columns.PLAN_ID)
    private Long planId;

    @Nullable
    @EcmaSafeId
    @Equals(TPipeline.Columns.PROJECT_ID)
    private Long projectId;

    @Nullable
    @EcmaSafeId
    @Equals(TPipeline.Columns.GIT_REPO_ID)
    private Long gitRepoId;

    @Nullable
    @Equals(TPipeline.Columns.STATUS)
    private PipelineStatus status;

    @Nullable
    @LessThan(TPipeline.Columns.ID)
    private Long beforeId;

    @Nullable
    @LessThan(TPipeline.Columns.IID)
    private Integer beforeIid;

    @Nullable
    @GreaterThan(TPipeline.Columns.IID)
    private Integer afterIid;

    @Nullable
    @GreaterThan(TPipeline.Columns.CREATED_AT)
    private Instant createdAfter;

    @Nullable
    @LessThan(TPipeline.Columns.CREATED_AT)
    private Instant createdBefore;
}
