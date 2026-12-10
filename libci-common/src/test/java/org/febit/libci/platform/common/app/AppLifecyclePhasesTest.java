/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.app;

import org.junit.jupiter.api.Test;
import org.springframework.boot.web.server.WebServer;
import org.springframework.boot.web.server.context.WebServerGracefulShutdownLifecycle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class AppLifecyclePhasesTest {

    @Test
    void realtimeShutdownPrecedesWebServerShutdown() {
        var webShutdown = new WebServerGracefulShutdownLifecycle(mock(WebServer.class));
        assertThat(AppLifecyclePhases.REALTIME_SHUTDOWN)
                .isGreaterThan(webShutdown.getPhase());
    }
}
