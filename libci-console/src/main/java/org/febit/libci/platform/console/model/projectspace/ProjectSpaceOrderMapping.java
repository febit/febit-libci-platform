/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TProjectSpace;

import java.time.Instant;

@lombok.Getter
public class ProjectSpaceOrderMapping {

    @CriterionMapping(TProjectSpace.Columns.ID)
    private Long id;
    @CriterionMapping(TProjectSpace.Columns.NAME)
    private String name;
    @CriterionMapping(TProjectSpace.Columns.PATH)
    private String path;
    @CriterionMapping(TProjectSpace.Columns.FULL_PATH)
    private String fullPath;
    @CriterionMapping(TProjectSpace.Columns.UPDATED_AT)
    private Instant updatedAt;
}
