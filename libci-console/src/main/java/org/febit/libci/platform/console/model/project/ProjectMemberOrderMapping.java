/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TProjectMember;

import java.time.Instant;

@lombok.Getter
public class ProjectMemberOrderMapping {

    @CriterionMapping(TProjectMember.Columns.ID)
    private Long id;

    @CriterionMapping(TProjectMember.Columns.UPDATED_AT)
    private Instant updatedAt;
}
