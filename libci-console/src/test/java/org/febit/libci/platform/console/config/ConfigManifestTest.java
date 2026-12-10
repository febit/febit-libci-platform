/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.config;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.test.config.ConfigBaselineChecks;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ConfigManifestTest {

    private static final String MANIFEST = "application.yml";

    private static final List<String> IMPORTS = List.of(
            "libci-config/common.yml",
            "libci-console.yml"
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
    void uploadsAreLiftedAboveTheFrameworkDefault() {
        assertThat(ConfigBaselineChecks.value(IMPORTS, "spring.servlet.multipart.max-file-size"))
                .isEqualTo("10MB");
    }

    @Test
    void storageDirsStayDerivedFromTheSingleRoot() {
        assertThat(ConfigBaselineChecks.value(IMPORTS, "app.biz.avatars.store-dir"))
                .isEqualTo("${app.local-storage.root-dir}/avatars");
    }
}
