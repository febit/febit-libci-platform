/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.config;

import lombok.experimental.UtilityClass;

@UtilityClass
public class WebhookHeaders {

    public static final String HEADER_PROVIDER = "x-libci-provider";
    public static final String HEADER_ACTION = "x-libci-action";
    public static final String HEADER_TRIGGER_RK = "x-libci-trigger-rk";
    public static final String HEADER_RETRY = "x-libci-retry";
}
