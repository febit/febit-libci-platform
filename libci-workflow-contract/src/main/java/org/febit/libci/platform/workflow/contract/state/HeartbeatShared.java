/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

public record HeartbeatShared(long leaseId) {

    public static HeartbeatShared of(long leaseId) {
        return new HeartbeatShared(leaseId);
    }
}
