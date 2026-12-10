/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.avatar;

import org.jspecify.annotations.Nullable;

/**
 * Bitmap-only input formats. Detect by magic bytes, never by extension or client media type (untrusted); vector parsers
 * are excluded (attack surface).
 */
@lombok.RequiredArgsConstructor
public enum AvatarImageFormat {

    PNG("png", "png", new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}),
    JPEG("jpg", "jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
    GIF("gif", "gif", new byte[]{'G', 'I', 'F', '8'}),
    ;

    private final String extension;
    private final String readerName;
    private final byte[] magic;

    @Nullable
    public static AvatarImageFormat probe(byte[] head) {
        for (var format : values()) {
            if (matches(head, format.magic)) {
                return format;
            }
        }
        return null;
    }

    private static boolean matches(byte[] head, byte[] magic) {
        if (head.length < magic.length) {
            return false;
        }
        for (int i = 0; i < magic.length; i++) {
            if (head[i] != magic[i]) {
                return false;
            }
        }
        return true;
    }

    public String extension() {
        return extension;
    }

    public String readerName() {
        return readerName;
    }

    public AvatarImageFormat originalFormat() {
        return this == GIF ? PNG : this;
    }
}
