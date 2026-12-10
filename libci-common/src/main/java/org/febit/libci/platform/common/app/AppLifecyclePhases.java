/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.app;

import lombok.experimental.UtilityClass;

@UtilityClass
public class AppLifecyclePhases {

    /**
     * Must stay above the web-server shutdown phases: long-lived channels release connections only from their own
     * {@code stop()}, otherwise shutdown blocks until {@code spring.lifecycle.timeout-per-shutdown-phase} expires.
     */
    public static final int REALTIME_SHUTDOWN = Integer.MAX_VALUE - 10;
}
