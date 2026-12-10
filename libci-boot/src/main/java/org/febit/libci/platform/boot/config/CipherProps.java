/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.SecretNotBlank;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.Map;

@Validated
@ConfigurationProperties(prefix = "app.cipher", ignoreUnknownFields = false)
public record CipherProps(
        @NotEmpty
        Map<String, @Valid CipherKey> keys
) {

    public record CipherKey(
            @NotBlank
            String active,

            @NotEmpty
            List<@Valid KeyEntry> versions
    ) {
    }

    public record KeyEntry(
            @NotBlank
            String version,

            @SecretNotBlank
            SecretString key,

            @NotBlank
            String alg
    ) {
    }
}
