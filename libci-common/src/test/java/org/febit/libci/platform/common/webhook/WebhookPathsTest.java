/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.webhook;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookPathsTest {

    @Test
    void giteaPath() {
        assertThat(WebhookPaths.GITEA).isEqualTo("/api/v1/integ/webhooks/gitea");
    }
}
