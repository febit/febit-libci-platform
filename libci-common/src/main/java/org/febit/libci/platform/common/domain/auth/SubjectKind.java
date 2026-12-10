/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.febit.lang.util.Maps;

import org.jspecify.annotations.Nullable;

import java.util.Map;

public enum SubjectKind {
    USER,
    BOT,
    RUNNER,
    RUNNER_JOB,
    INTERNAL,
    GIT_WEBHOOK,
    /**
     * An actor attributed to an external system (e.g. a git provider delivering a webhook). It is attribution-only:
     * never an authenticated principal, so it holds no token and no implicit permission code.
     */
    EXTERNAL,
    ;

    private static final Map<String, SubjectKind> MAPPING = Maps.mappingMultiKeys(
            values(),
            Enum::name,
            item -> item.name().toLowerCase()
    );

    @Nullable
    public static SubjectKind find(@Nullable String value) {
        return value == null ? null : MAPPING.get(value);
    }

    public static SubjectKind of(String value) {
        var result = find(value);
        if (result == null) {
            throw new IllegalArgumentException("Unknown token kind: " + value);
        }
        return result;
    }

    public boolean isRunnerJob() {
        return this == RUNNER_JOB;
    }

    public boolean isRunner() {
        return this == RUNNER;
    }

    public boolean isUser() {
        return this == USER;
    }

    public boolean isBot() {
        return this == BOT;
    }

    public boolean isAccount() {
        return this == USER || this == BOT;
    }
}
