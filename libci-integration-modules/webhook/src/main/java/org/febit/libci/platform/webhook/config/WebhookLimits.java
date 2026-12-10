/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.config;

import lombok.experimental.UtilityClass;

@UtilityClass
public class WebhookLimits {

    public static final int MAX_PAYLOAD_BYTES = 4 * 1024 * 1024;
}
