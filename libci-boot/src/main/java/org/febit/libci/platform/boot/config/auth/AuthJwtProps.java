/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config.auth;

import org.febit.common.jwt.JwtCodecProps;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

@Validated
@ConfigurationProperties(prefix = "app.auth", ignoreUnknownFields = false)
public record AuthJwtProps(
        @NotNull
        @Valid
        @NestedConfigurationProperty
        JwtCodecProps jwt
) {
}
