/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import org.febit.libci.platform.workflow.component.etcd.HeartbeatLease;

import static org.mockito.Mockito.mock;

public final class HeartbeatLeaseMocks {

    private HeartbeatLeaseMocks() {
    }

    @SuppressWarnings("unchecked")
    public static <K> HeartbeatLease<K> mockLease(Class<K> keyType) {
        return mock(HeartbeatLease.class);
    }
}
