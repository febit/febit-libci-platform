/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model;

import org.febit.libci.platform.jmodel.po.GitWebhookPO;

public record GitWebhookSubscription(
        Long webhookId,
        Long repoId,
        Long projectId,
        boolean enabled
) {

    public static GitWebhookSubscription of(GitWebhookPO row) {
        return new GitWebhookSubscription(
                row.getId(),
                row.getRepoId(),
                row.getProjectId(),
                Boolean.TRUE.equals(row.getEnabled())
        );
    }
}
