/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.integration.config;

import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

import org.febit.libci.platform.test.config.ConfigBaselineChecks;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ConfigManifestTest {

    private static final String MANIFEST = "application.yml";

    private static final List<String> IMPORTS = List.of(
            "libci-config/common.yml",
            "libci-runner-coordinator.yml",
            "libci-webhook.yml",
            "libci-integration.yml"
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
    void peerBaselinesDoNotOverlap() {
        ConfigBaselineChecks.assertPeersDisjoint(IMPORTS);
    }

    @Test
    void jobFetchDefaultsComeFromTheCoordinatorModule() {
        assertThat(ConfigBaselineChecks.value(IMPORTS, "app.biz.job-fetch.timeout"))
                .isEqualTo("15s");
    }

    @Test
    void webhookDefaultsComeFromTheWebhookModule() {
        assertThat(String.valueOf(ConfigBaselineChecks.value(
                IMPORTS, "app.integration.webhook.trigger.retry.max-retries")))
                .isEqualTo("5");
    }

    @Test
    void webhookConsumerParamsFollowTheDefaultFactory() {
        for (var name : List.of("concurrency", "prefetch", "missing-queues-fatal")) {
            assertThat(ConfigBaselineChecks.value(
                    IMPORTS, "app.integration.webhook.trigger.consumer." + name))
                    .as("consumer.%s must reference the default factory's same-named key", name)
                    .isEqualTo("${spring.rabbitmq.listener.simple." + name + "}");
            assertThat(ConfigBaselineChecks.value(
                    IMPORTS, "spring.rabbitmq.listener.simple." + name))
                    .as("%s must be provided by some baseline", name)
                    .isNotNull();
        }
    }

    @Test
    void uploadsAcceptArtifactsUpToOneGb() {
        assertThat(ConfigBaselineChecks.value(IMPORTS, "spring.servlet.multipart.max-file-size"))
                .isEqualTo("1GB");
    }

    @Test
    void traceCapBaselineIsExplicit() {
        assertThat(ConfigBaselineChecks.value(IMPORTS, "app.biz.jobs-trace.max-bytes"))
                .as("module baseline default only; runtime profiles may override")
                .isEqualTo("256MB");
    }

    @Test
    void artifactCapDoesNotExceedTheMultipartLimit() {
        assertThat(DataSize.parse(String.valueOf(
                ConfigBaselineChecks.value(IMPORTS, "app.biz.jobs-artifacts.max-bytes"))))
                .as("a lower multipart baseline would reject the upload before the service answers 413")
                .isLessThanOrEqualTo(DataSize.parse(String.valueOf(
                        ConfigBaselineChecks.value(IMPORTS, "spring.servlet.multipart.max-file-size"))));
    }
}
