/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.security;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * A secret that stays redacted in logs and {@code toString()}, but serializes to JSON as its plain value.
 */
@EqualsAndHashCode
@RequiredArgsConstructor(staticName = "of")
@Schema(type = "string", format = "password")
public final class SecretString implements SensitiveValue {

    @lombok.NonNull
    private final String value;

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static @Nullable SecretString ofNullable(@Nullable String value) {
        return value == null ? null : of(value);
    }

    @JsonValue
    public String reveal() {
        return value;
    }

    public int length() {
        return value.length();
    }

    public boolean isEmpty() {
        return value.isEmpty();
    }

    public boolean isBlank() {
        return value.isBlank();
    }

    public boolean startsWith(String prefix) {
        return value.startsWith(prefix);
    }

    public boolean startsWithIgnoreCase(String prefix) {
        return value.regionMatches(true, 0, prefix, 0, prefix.length());
    }

    public SecretString prepend(String prefix) {
        return of(prefix + value);
    }

    public SecretString append(String suffix) {
        return of(value + suffix);
    }

    public SecretString stripPrefix(String prefix) {
        return startsWith(prefix) ? of(value.substring(prefix.length())) : this;
    }

    public SecretString stripPrefixIgnoreCase(String prefix) {
        return startsWithIgnoreCase(prefix) ? of(value.substring(prefix.length())) : this;
    }

    public SecretString stripSuffix(String suffix) {
        return value.endsWith(suffix) ? of(value.substring(0, length() - suffix.length())) : this;
    }

    @Override
    public String toString() {
        return "SecretString[<redacted>]";
    }
}
