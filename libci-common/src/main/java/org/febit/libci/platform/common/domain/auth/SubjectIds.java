/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.apache.commons.lang3.StringUtils;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

@UtilityClass
public class SubjectIds {

    public static final int MAX_LENGTH = 128;

    public static String scope(SubjectKind kind) {
        return switch (kind) {
            case USER -> "user";
            case BOT -> "bot";
            case RUNNER, RUNNER_JOB -> "runner";
            case INTERNAL -> "internal";
            case GIT_WEBHOOK -> "git_webhook";
            case EXTERNAL -> "external";
        };
    }

    public static String of(SubjectKind kind, long id) {
        return scope(kind) + ":" + id;
    }

    public static String of(SubjectKind kind, String code) {
        return truncate(scope(kind) + ":" + code);
    }

    /**
     * Row id carried as the whole code, e.g. {@code user:201} → {@code 201}. A code naming something else (an
     * upstream login, a composite form) has no row id and yields {@code null}.
     */
    @Nullable
    public static Long idOf(@Nullable String identity) {
        var parsed = parse(identity);
        if (parsed == null || parsed.code().isEmpty()) {
            return null;
        }
        var code = parsed.code();
        if (!code.chars().allMatch(Character::isDigit)) {
            return null;
        }
        try {
            return Long.valueOf(code);
        } catch (NumberFormatException e) {
            // Digits only, yet wider than a long: not a row id.
            return null;
        }
    }

    /**
     * Splits on the first {@code :}; {@code code} may itself contain {@code :}.
     */
    @Nullable
    public static Identity parse(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        var at = raw.indexOf(':');
        if (at <= 0 || at == raw.length() - 1) {
            return null;
        }
        return new Identity(raw.substring(0, at), raw.substring(at + 1));
    }

    @Nullable
    public static String truncate(@Nullable String raw) {
        return StringUtils.truncate(raw, MAX_LENGTH);
    }

    public record Identity(String scope, String code) {
    }
}
