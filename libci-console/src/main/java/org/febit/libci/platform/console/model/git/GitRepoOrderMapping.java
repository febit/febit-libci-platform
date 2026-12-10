/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TGitRepo;

import java.time.Instant;

@lombok.Getter
public class GitRepoOrderMapping {

    @CriterionMapping(TGitRepo.Columns.ID)
    private Long id;
    @CriterionMapping(TGitRepo.Columns.NAME)
    private String name;
    @CriterionMapping(TGitRepo.Columns.PATH)
    private String path;
    @CriterionMapping(TGitRepo.Columns.CREATED_AT)
    private Instant createdAt;
    @CriterionMapping(TGitRepo.Columns.UPDATED_AT)
    private Instant updatedAt;
}
