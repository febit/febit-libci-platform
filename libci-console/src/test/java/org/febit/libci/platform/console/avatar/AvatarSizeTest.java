/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AvatarSizeTest {

    @Test
    void longestEdgePicksMax() {
        assertThat(new AvatarSize(100, 80).longestEdge()).isEqualTo(100);
        assertThat(new AvatarSize(40, 120).longestEdge()).isEqualTo(120);
        assertThat(new AvatarSize(64, 64).longestEdge()).isEqualTo(64);
    }
}
