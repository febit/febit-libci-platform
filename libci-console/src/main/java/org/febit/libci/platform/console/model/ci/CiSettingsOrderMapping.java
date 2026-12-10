/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ci;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TCiSettings;

import java.time.Instant;

@lombok.Getter
public class CiSettingsOrderMapping {

    @CriterionMapping(TCiSettings.Columns.ID)
    private Long id;
    @CriterionMapping(TCiSettings.Columns.CREATED_AT)
    private Instant createdAt;
    @CriterionMapping(TCiSettings.Columns.UPDATED_AT)
    private Instant updatedAt;
}
