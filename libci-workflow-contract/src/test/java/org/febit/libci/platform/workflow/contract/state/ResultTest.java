/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ResultTest {

    @Test
    void ofCarriesAllOutcomeFields() {
        var result = Result.of(true, false, 1, "boom", "cs", 10L);

        assertThat(result.failureAllowed()).isTrue();
        assertThat(result.shouldRetry()).isFalse();
        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.failureReason()).isEqualTo("boom");
        assertThat(result.checksum()).isEqualTo("cs");
        assertThat(result.sizeBytes()).isEqualTo(10L);
    }

    @Test
    void ofReasonDefaultsToNonRetryableFailure() {
        var result = Result.ofReason("boom");

        assertThat(result.failureAllowed()).isFalse();
        assertThat(result.shouldRetry()).isFalse();
        assertThat(result.failureReason()).isEqualTo("boom");
        assertThat(result.exitCode()).isNull();
        assertThat(result.checksum()).isNull();
        assertThat(result.sizeBytes()).isNull();
    }
}
