/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.client.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import org.febit.libci.platform.common.security.SecretString;

import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

import java.net.URI;

@Validated
@ConfigurationProperties(prefix = "app.workflow.client", ignoreUnknownFields = false)
public record WorkflowClientProps(
        @NotNull
        URI baseUrl,

        @Nullable
        SecretString token
) {
}
