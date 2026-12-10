/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.webhook;

import lombok.experimental.UtilityClass;

@UtilityClass
public class WebhookPaths {

    public static final String GITEA = "/api/v1/integ/webhooks/gitea";
    public static final String GITLAB = "/api/v1/integ/webhooks/gitlab";
}
