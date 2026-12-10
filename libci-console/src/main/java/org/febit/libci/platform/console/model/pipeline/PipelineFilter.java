/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.pipeline;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;
import org.jooq.Condition;
import org.jooq.DSLContext;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.console.repository.dao.Sql;
import org.febit.libci.platform.jmodel.table.TPipeline;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.constraints.Positive;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(PipelineOrderMapping.class)
public class PipelineFilter implements SearchForm {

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
    @In(TPipeline.Columns.GIT_REPO_ID)
    private List<@EcmaSafeId Long> gitRepoIds;

    @Nullable
    @Equals(TPipeline.Columns.STATUS)
    private PipelineStatus status;

    @Nullable
    @Positive
    @LessThan(TPipeline.Columns.IID)
    private Integer beforeIid;

    @Nullable
    @Positive
    @GreaterThan(TPipeline.Columns.IID)
    private Integer afterIid;

    @Nullable
    @Hidden
    private Long accessBy;

    @Override
    public void apply(DSLContext dsl, Consumer<Condition> consumer) {
        if (accessBy == null) {
            return;
        }
        consumer.accept(Sql.hasProjectAccess(dsl, TPipeline.PIPELINE.PROJECT_ID, accessBy));
    }
}
