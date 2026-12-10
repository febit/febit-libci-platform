/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.avatar;

public record AvatarCrop(
        int x,
        int y,
        int w,
        int h
) {

    public static AvatarCrop centered(int width, int height) {
        int size = Math.min(width, height);
        int x = (width - size) / 2;
        int y = (height - size) / 2;
        return new AvatarCrop(x, y, size, size);
    }
}
