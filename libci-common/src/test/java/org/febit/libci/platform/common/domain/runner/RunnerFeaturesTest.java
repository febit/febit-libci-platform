/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.runner;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import static org.febit.common.test.jsonpath.JsonPathAssert.assertJsonPath;

class RunnerFeaturesTest {

    @Test
    void serializesSnakeCaseKeys() {
        var features = RunnerFeatures.builder()
                .fallbackCacheKeys(true)
                .uploadMultipleArtifacts(false)
                .multiBuildSteps(true)
                .vaultSecrets(false)
                .jobInputs(true)
                .build();

        assertJsonPath(JacksonUtils.toNamedMap(features))
                .isEqualTo("$.fallback_cache_keys", true)
                .isEqualTo("$.upload_multiple_artifacts", false)
                .isEqualTo("$.multi_build_steps", true)
                .isEqualTo("$.vault_secrets", false)
                .isEqualTo("$.job_inputs", true);
    }

    @Test
    void builderDefaultsToNullFeatures() {
        var features = RunnerFeatures.builder().build();

        assertJsonPath(JacksonUtils.toNamedMap(features))
                .isNull("$.variables")
                .isNull("$.image")
                .isNull("$.services");
    }
}
