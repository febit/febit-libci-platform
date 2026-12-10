/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * Validates the storage root the {@code store-dir} values reference.
 * A missing root must fail binding instead of binding a literal {@code ${...}} path.
 */
@Validated
@ConfigurationProperties(prefix = "app.local-storage", ignoreUnknownFields = false)
public record LocalStorageProps(
        @NotBlank
        String rootDir
) {
}
