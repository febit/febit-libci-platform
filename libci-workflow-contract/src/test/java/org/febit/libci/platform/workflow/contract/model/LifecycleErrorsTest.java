/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LifecycleErrorsTest {

    @Test
    void allStatusesAreValidHttp() {
        for (var e : LifecycleErrors.values()) {
            assertThat(e.getStatus())
                    .as("code=%s", e.name())
                    .isBetween(100, 599);
        }
    }

    @Test
    void notFoundConstantsAre404() {
        assertThat(LifecycleErrors.LIFECYCLE_PIPELINE_NOT_FOUND.getStatus()).isEqualTo(404);
        assertThat(LifecycleErrors.LIFECYCLE_STAGE_NOT_FOUND.getStatus()).isEqualTo(404);
        assertThat(LifecycleErrors.LIFECYCLE_JOB_NOT_FOUND.getStatus()).isEqualTo(404);
    }

    @Test
    void casFailedReturnsConflictResponse() {
        IResponse<Void> resp = LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.<Void>casFailed("pipeline:1").toResponse();
        assertThat(resp.getStatus()).isEqualTo(409);
        assertThat(resp.isFailed()).isTrue();
        assertThat(resp.getCode()).isEqualTo(LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED.name());
    }
}
