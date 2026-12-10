/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import org.jspecify.annotations.Nullable;

@Validated
@ConfigurationProperties(prefix = "app.flyway", ignoreUnknownFields = false)
public record FlywayProps(
        @Nullable
        Mode mode
) {

    public enum Mode {
        MIGRATE,
        VALIDATE,
        NOOP
    }

    public FlywayProps {
        if (mode == null) {
            mode = Mode.VALIDATE;
        }
    }
}
