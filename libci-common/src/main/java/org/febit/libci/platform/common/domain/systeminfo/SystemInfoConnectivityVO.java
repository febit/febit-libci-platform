/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.systeminfo;

import org.jspecify.annotations.Nullable;

public record SystemInfoConnectivityVO(
        SystemInfoConnectivityStatus status,
        /**
         * {@code null} when the probe failed before any timing was taken.
         */
        @Nullable Long latencyMs
) {

    public static SystemInfoConnectivityVO of(SystemInfoConnectivityStatus status) {
        return new SystemInfoConnectivityVO(status, null);
    }

    public static SystemInfoConnectivityVO of(SystemInfoConnectivityStatus status, long latencyMs) {
        return new SystemInfoConnectivityVO(status, latencyMs);
    }
}
