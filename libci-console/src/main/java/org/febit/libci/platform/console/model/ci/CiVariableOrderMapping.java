/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ci;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TCiVariable;

import java.time.Instant;

@lombok.Getter
public class CiVariableOrderMapping {

    @CriterionMapping(TCiVariable.Columns.ID)
    private Long id;
    @CriterionMapping(TCiVariable.Columns.KEY)
    private String key;
    @CriterionMapping(TCiVariable.Columns.NAMESPACE)
    private String namespace;
    @CriterionMapping(TCiVariable.Columns.CREATED_AT)
    private Instant createdAt;
    @CriterionMapping(TCiVariable.Columns.UPDATED_AT)
    private Instant updatedAt;
}
