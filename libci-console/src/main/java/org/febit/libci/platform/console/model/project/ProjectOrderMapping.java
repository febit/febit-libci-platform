/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TProject;

import java.time.Instant;

@lombok.Getter
public class ProjectOrderMapping {

    @CriterionMapping(TProject.Columns.ID)
    private Long id;
    @CriterionMapping(TProject.Columns.NAME)
    private String name;
    @CriterionMapping(TProject.Columns.PATH)
    private String path;
    @CriterionMapping(TProject.Columns.FULL_PATH)
    private String fullPath;
    @CriterionMapping(TProject.Columns.UPDATED_AT)
    private Instant updatedAt;
}
