/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TGitInstance;

import java.time.Instant;

@lombok.Getter
public class GitInstanceOrderMapping {

    @CriterionMapping(TGitInstance.Columns.ID)
    private Long id;

    @CriterionMapping(TGitInstance.Columns.NAME)
    private String name;

    @CriterionMapping(TGitInstance.Columns.SLUG)
    private String slug;

    @CriterionMapping(TGitInstance.Columns.CREATED_AT)
    private Instant createdAt;

    @CriterionMapping(TGitInstance.Columns.UPDATED_AT)
    private Instant updatedAt;
}
