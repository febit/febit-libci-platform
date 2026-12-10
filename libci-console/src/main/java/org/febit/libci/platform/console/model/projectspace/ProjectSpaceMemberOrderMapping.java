/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TProjectSpaceMember;

import java.time.Instant;

@lombok.Getter
public class ProjectSpaceMemberOrderMapping {

    @CriterionMapping(TProjectSpaceMember.Columns.ID)
    private Long id;

    @CriterionMapping(TProjectSpaceMember.Columns.UPDATED_AT)
    private Instant updatedAt;
}
