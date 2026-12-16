/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.workflow;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.stage.StageStatus;

import static org.assertj.core.api.Assertions.assertThat;

class StageFateTest {

    @TableTest("""
            Scenario | fate   | expectStatus | expectWeight
            fine     | FINE   | SUCCESS      | 10
            fail     | FAIL   | FAILED       | 30
            cancel   | CANCEL | CANCELED     | 40
            """)
    void mapsToCompleteStatus(StageFate fate, StageStatus expectStatus, int expectWeight) {
        assertThat(fate.toCompleteStatus()).as("status of %s", fate).isEqualTo(expectStatus);
        assertThat(fate.weight()).as("weight of %s", fate).isEqualTo(expectWeight);
    }

    @Test
    void weightIsOrderedFromFineToCancel() {
        assertThat(StageFate.FINE.weight())
                .isLessThan(StageFate.FAIL.weight());
        assertThat(StageFate.FAIL.weight())
                .isLessThan(StageFate.CANCEL.weight());
    }

    @Test
    void merge_returnsHeavierFate() {
        assertThat(StageFate.FINE.merge(StageFate.FAIL)).isEqualTo(StageFate.FAIL);
        assertThat(StageFate.FAIL.merge(StageFate.FINE)).isEqualTo(StageFate.FAIL);
        assertThat(StageFate.FAIL.merge(StageFate.CANCEL)).isEqualTo(StageFate.CANCEL);
    }

    @Test
    void merge_equalWeightsReturnSelfForIdentityShortCircuit() {
        assertThat(StageFate.CANCEL.merge(StageFate.CANCEL)).isSameAs(StageFate.CANCEL);
    }
}
