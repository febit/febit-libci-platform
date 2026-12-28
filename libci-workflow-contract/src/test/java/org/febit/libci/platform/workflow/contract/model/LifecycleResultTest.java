/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LifecycleResultTest {

    @Test
    void okWithoutValueHasNoError() {
        var result = LifecycleResult.<String>ok();

        assertThat(result.isOk()).isTrue();
        assertThat(result.value()).isNull();
        assertThat(result.error()).isNull();
        assertThat(result.message()).isNull();
        assertThat(result.toResponse().isSuccess()).isTrue();
    }

    @Test
    void okWithValueCarriesData() {
        var result = LifecycleResult.ok("done");

        assertThat(result.isOk()).isTrue();
        assertThat(result.value()).isEqualTo("done");
        assertThat(result.toResponse().getData()).isEqualTo("done");
        assertThat(result.toVoidResponse().getData()).isNull();
    }

    @Test
    void failedFormatsDetailAndMapsToResponse() {
        var result = LifecycleResult.<String>failed(
                LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED,
                "Concurrent modification detected: {0}", "pipeline:1");

        assertThat(result.isOk()).isFalse();
        assertThat(result.value()).isNull();
        assertThat(result.error()).isEqualTo(LifecycleErrors.LIFECYCLE_PIPELINE_CAS_FAILED);
        assertThat(result.message()).isEqualTo("Concurrent modification detected: pipeline:1");
        assertThat(result.toResponse().getStatus()).isEqualTo(409);
        assertThat(result.toResponse().getCode()).isEqualTo("LIFECYCLE_PIPELINE_CAS_FAILED");
        assertThat(result.toVoidResponse().getStatus()).isEqualTo(409);
    }

    @Test
    void propagatePreservesErrorAndRejectsOk() {
        var error = LifecycleResult.<String>failed(LifecycleErrors.LIFECYCLE_JOB_NOT_FOUND, "missing");
        var propagated = error.<Integer>propagate();

        assertThat(propagated.error()).isEqualTo(LifecycleErrors.LIFECYCLE_JOB_NOT_FOUND);
        assertThat(propagated.message()).isEqualTo("missing");
        assertThatThrownBy(() -> LifecycleResult.ok("done").propagate())
                .isInstanceOf(IllegalStateException.class);
    }
}
