/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.runner;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TRunner;

import java.time.Instant;

@lombok.Getter
public class RunnerOrderMapping {

    @CriterionMapping(TRunner.Columns.ID)
    private Long id;
    @CriterionMapping(TRunner.Columns.NAME)
    private String name;
    @CriterionMapping(TRunner.Columns.CREATED_AT)
    private Instant createdAt;
    @CriterionMapping(TRunner.Columns.UPDATED_AT)
    private Instant updatedAt;
}
