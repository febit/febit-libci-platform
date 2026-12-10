/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.avatar;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AvatarMetaTest {

    @Test
    void uploadedHasOriginalAndNoCrop() {
        var meta = AvatarMeta.uploaded(AvatarImageFormat.PNG, 100, 80);
        assertThat(meta.crop()).isNull();
        assertThat(meta.originalFormat()).isEqualTo(AvatarImageFormat.PNG);
        assertThat(meta.original().w()).isEqualTo(100);
        assertThat(meta.original().h()).isEqualTo(80);
    }

    @Test
    void appliedKeepsCropAndOriginal() {
        var crop = AvatarCrop.centered(100, 80);
        var meta = AvatarMeta.applied(crop, AvatarImageFormat.JPEG, 50, 50);
        assertThat(meta.crop()).isEqualTo(crop);
        assertThat(meta.originalFormat()).isEqualTo(AvatarImageFormat.JPEG);
    }

    @Test
    void originalFormatNullWhenNoOriginal() {
        assertThat(new AvatarMeta(null, null).originalFormat()).isNull();
    }
}
