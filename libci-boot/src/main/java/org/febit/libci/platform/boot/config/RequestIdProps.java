/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import org.jspecify.annotations.Nullable;

import java.util.List;

@Validated
@ConfigurationProperties(prefix = "app.request-id", ignoreUnknownFields = false)
public record RequestIdProps(
        @Nullable
        List<String> trustedPathPrefixes
) {

    public RequestIdProps {
        trustedPathPrefixes = trustedPathPrefixes == null
                ? List.of()
                : List.copyOf(trustedPathPrefixes);
    }
}
