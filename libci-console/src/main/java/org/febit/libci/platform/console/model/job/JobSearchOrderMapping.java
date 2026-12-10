/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.job;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TJob;

import java.time.Instant;

@lombok.Getter
public class JobSearchOrderMapping {

    @CriterionMapping(TJob.Columns.ID)
    private Long id;

    @CriterionMapping(TJob.Columns.IID)
    private Integer iid;

    @CriterionMapping(TJob.Columns.CREATED_AT)
    private Instant createdAt;
}
