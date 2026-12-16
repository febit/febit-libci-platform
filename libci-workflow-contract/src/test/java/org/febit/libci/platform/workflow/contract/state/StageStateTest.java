/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.workflow.StageFate;

import static org.assertj.core.api.Assertions.assertThat;

class StageStateTest {

    @Test
    void ofWaitingStartsFineAndWaiting() {
        var s = StageState.ofWaiting();
        assertThat(s.status()).isEqualTo(StageStatus.WAITING);
        assertThat(s.fate()).isEqualTo(StageFate.FINE);
        assertThat(s.initiatedAt()).isNotNull();
    }

}
