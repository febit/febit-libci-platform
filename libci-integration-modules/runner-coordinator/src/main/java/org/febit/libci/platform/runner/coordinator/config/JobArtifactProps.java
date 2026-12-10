/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Validated
@ConfigurationProperties(prefix = "app.biz.jobs-artifacts", ignoreUnknownFields = false)
public record JobArtifactProps(
        @NotBlank
        String storeDir,

        @NotNull
        @Positive
        Integer dependencyTokenExpireSeconds,

        // Keep at or below spring.servlet.multipart.max-file-size, or the container rejects the upload first.
        @NotNull
        DataSize maxBytes
) {
}
