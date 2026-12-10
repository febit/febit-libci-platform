/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import org.febit.libci.platform.webhook.model.GitWebhookSubscription;

import java.io.InputStream;

@lombok.Builder(
        builderClassName = "Builder"
)
public record GiteaWebhookDelivery(
        String id,
        GitWebhookSubscription subscription,
        String eventType,
        InputStream content
) {

}
