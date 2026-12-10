/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;

import java.util.List;

@Validated
@ConfigurationProperties(prefix = "app.runner.masking", ignoreUnknownFields = false)
public record VariableMaskingProps(
        @Nullable
        List<@NotBlank String> keyPatterns
) {

    public VariableMaskingProps {
        keyPatterns = keyPatterns == null ? List.of() : List.copyOf(keyPatterns);
    }
}
