/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.pipeline;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TPipeline;

import java.time.Instant;

@lombok.Getter
public class PipelineOrderMapping {

    @CriterionMapping(TPipeline.Columns.IID)
    private Integer iid;
    @CriterionMapping(TPipeline.Columns.CREATED_AT)
    private Instant createdAt;
    @CriterionMapping(TPipeline.Columns.STARTED_AT)
    private Instant startedAt;
    @CriterionMapping(TPipeline.Columns.COMPLETED_AT)
    private Instant completedAt;
}
