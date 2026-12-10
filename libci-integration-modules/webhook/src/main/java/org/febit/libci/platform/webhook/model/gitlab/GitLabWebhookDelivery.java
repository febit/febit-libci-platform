/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitlab;

import org.febit.libci.platform.webhook.model.GitWebhookSubscription;

import java.io.InputStream;

@lombok.Builder(
        builderClassName = "Builder"
)
public record GitLabWebhookDelivery(
        String id,
        GitWebhookSubscription subscription,
        String eventType,
        InputStream content
) {
}
