/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Validated
@ConfigurationProperties(prefix = "app.biz.avatars", ignoreUnknownFields = false)
public record AvatarProps(
        @NotBlank
        String storeDir,

        @NotNull
        DataSize uploadMax,

        @NotNull
        @Positive
        Integer sourceMaxEdge,

        @NotNull
        @Positive
        Integer originalMaxEdge
) {
}
