/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HeartbeatSharedTest {

    @Test
    void ofCarriesLeaseId() {
        assertThat(HeartbeatShared.of(7L).leaseId()).isEqualTo(7L);
    }
}
