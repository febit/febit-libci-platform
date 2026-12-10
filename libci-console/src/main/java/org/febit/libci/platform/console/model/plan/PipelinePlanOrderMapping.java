/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.plan;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TPipelinePlan;

import java.time.Instant;

@lombok.Getter
public class PipelinePlanOrderMapping {

    @CriterionMapping(TPipelinePlan.Columns.ID)
    private Long id;
    @CriterionMapping(TPipelinePlan.Columns.NAME)
    private String name;
    @CriterionMapping(TPipelinePlan.Columns.CREATED_AT)
    private Instant createdAt;
    @CriterionMapping(TPipelinePlan.Columns.UPDATED_AT)
    private Instant updatedAt;
}
