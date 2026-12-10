/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.systeminfo;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class SystemInfoConnectivityVOTest {

    @Test
    void keepsMeasuredLatency() {
        var connectivity = SystemInfoConnectivityVO.of(SystemInfoConnectivityStatus.OK, 12L);

        assertEquals(SystemInfoConnectivityStatus.OK, connectivity.status());
        assertThat(connectivity.latencyMs()).isEqualTo(12L);
    }

    @Test
    void statusOnlyWhenLatencyWasNotMeasured() {
        var connectivity = SystemInfoConnectivityVO.of(SystemInfoConnectivityStatus.UNREACHABLE);

        assertEquals(SystemInfoConnectivityStatus.UNREACHABLE, connectivity.status());
        assertNull(connectivity.latencyMs());
    }
}
