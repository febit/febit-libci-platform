/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

public record AvatarSize(
        int width,
        int height
) {

    public int longestEdge() {
        return Math.max(width, height);
    }
}
