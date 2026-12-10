/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.plan;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;
import org.jooq.Condition;
import org.jooq.DSLContext;

import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.console.repository.dao.Sql;
import org.febit.libci.platform.jmodel.table.TPipelinePlan;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(PipelinePlanOrderMapping.class)
public class PipelinePlanFilter implements SearchForm {

    @Nullable
    @Equals(TPipelinePlan.Columns.GIT_REPO_ID)
    @EcmaSafeId
    private Long gitRepoId;

    @Nullable
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    @Equals(TPipelinePlan.Columns.REF)
    private String ref;

    @Nullable
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    @Equals(TPipelinePlan.Columns.ENTRY)
    private String entry;

    @Nullable
    @Hidden
    private Long accessBy;

    @Override
    public void apply(DSLContext dsl, Consumer<Condition> consumer) {
        if (accessBy == null) {
            return;
        }
        consumer.accept(Sql.hasProjectAccess(dsl, TPipelinePlan.PIPELINE_PLAN.PROJECT_ID, accessBy));
    }
}
