/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ci;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TCiVarNamespace;

import java.time.Instant;

@lombok.Getter
public class CiVarNamespaceOrderMapping {

    @CriterionMapping(TCiVarNamespace.Columns.ID)
    private Long id;
    @CriterionMapping(TCiVarNamespace.Columns.NAME)
    private String name;
    @CriterionMapping(TCiVarNamespace.Columns.TIER)
    private String tier;
    @CriterionMapping(TCiVarNamespace.Columns.CREATED_AT)
    private Instant createdAt;
    @CriterionMapping(TCiVarNamespace.Columns.UPDATED_AT)
    private Instant updatedAt;
}
