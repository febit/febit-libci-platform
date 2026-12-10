/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.avatar;

import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;

class AvatarCropTest {

    @TableTest("""
            Scenario   | width | height | expectX | expectY | expectW | expectH
            square     | 64    | 64     | 0       | 0       | 64      | 64
            landscape  | 200   | 100    | 50      | 0       | 100     | 100
            portrait   | 100   | 200    | 0       | 50      | 100     | 100
            odd width  | 101   | 51     | 25      | 0       | 51      | 51
            odd height | 51    | 101    | 0       | 25      | 51      | 51
            """)
    void centersSquareOfShorterSide(int width, int height, int expectX, int expectY, int expectW, int expectH) {
        assertThat(AvatarCrop.centered(width, height))
                .as("centered(%s, %s)", width, height)
                .isEqualTo(new AvatarCrop(expectX, expectY, expectW, expectH));
    }
}
