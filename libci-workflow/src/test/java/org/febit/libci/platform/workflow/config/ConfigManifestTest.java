/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.config;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.test.config.ConfigBaselineChecks;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ConfigManifestTest {

    private static final String MANIFEST = "application.yml";

    private static final List<String> IMPORTS = List.of(
            "libci-config/common.yml",
            "libci-workflow.yml"
    );

    @Test
    void importsBaselinesInPrecedenceOrder() {
        ConfigBaselineChecks.assertManifest(MANIFEST, IMPORTS);
    }

    @Test
    void manifestCarriesOnlyIdentity() {
        ConfigBaselineChecks.assertIdentityOnly(MANIFEST);
    }

    @Test
    void onlyThisRuntimeMigratesTheSchema() {
        assertThat(ConfigBaselineChecks.value(IMPORTS, "app.flyway.mode"))
                .isEqualTo("migrate");
    }

    @Test
    void internalCallersReuseTheRequestId() {
        assertThat(ConfigBaselineChecks.value(IMPORTS, "app.request-id.trusted-path-prefixes"))
                .isEqualTo(List.of("/api/v1/workflow/"));
    }
}
