/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TGitWebhook;

import java.time.Instant;

@lombok.Getter
public class GitWebhookAdminOrderMapping {

    @CriterionMapping(TGitWebhook.Columns.ID)
    private Long id;

    @CriterionMapping(TGitWebhook.Columns.NAME)
    private String name;

    @CriterionMapping(TGitWebhook.Columns.ENABLED)
    private Boolean enabled;

    @CriterionMapping(TGitWebhook.Columns.CREATED_AT)
    private Instant createdAt;

    @CriterionMapping(TGitWebhook.Columns.UPDATED_AT)
    private Instant updatedAt;
}
