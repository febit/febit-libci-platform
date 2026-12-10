/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.avatar;

import com.fasterxml.jackson.annotation.JsonProperty;

import org.jspecify.annotations.Nullable;

/**
 * JSON keys stay {@code master}/{@code masterFormat} so persisted metadata and API responses remain readable by
 * existing data and clients; only the code-level concept is named original.
 */
public record AvatarMeta(
        @Nullable AvatarCrop crop,
        @Nullable @JsonProperty("master") Original original
) {

    public static AvatarMeta uploaded(AvatarImageFormat fmt, int w, int h) {
        return new AvatarMeta(null, new Original(fmt, w, h));
    }

    public static AvatarMeta applied(AvatarCrop crop, AvatarImageFormat fmt, int w, int h) {
        return new AvatarMeta(crop, new Original(fmt, w, h));
    }

    @Nullable
    @JsonProperty("masterFormat")
    public AvatarImageFormat originalFormat() {
        return original == null ? null : original.fmt();
    }

    public record Original(
            AvatarImageFormat fmt,
            int w,
            int h
    ) {
    }
}
