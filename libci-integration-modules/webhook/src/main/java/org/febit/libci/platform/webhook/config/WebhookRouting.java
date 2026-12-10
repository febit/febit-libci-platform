/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.config;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;

import lombok.experimental.UtilityClass;

@UtilityClass
public class WebhookRouting {

    public static final String TRIGGER_BASE = "libci.integration.webhook.pipeline.trigger";
    public static final String TRIGGER_EXCHANGE = TRIGGER_BASE + ".ex";
    public static final String BINDING_KEY_ALL = "#";

    public static String routingKey(GitInstanceKind provider, GitEventKind kind) {
        if (provider == GitInstanceKind.OTHERS) {
            throw new IllegalArgumentException("Unsupported provider: " + provider);
        }
        return provider.name().toLowerCase() + "." + kind.getValue();
    }
}
