/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import org.febit.boot.auth.AuthSubject;

import org.febit.libci.platform.common.domain.avatar.AvatarMeta;

import org.jspecify.annotations.Nullable;

public interface AvatarDao {

    @Nullable
    AvatarMeta getAvatarMeta(Long id);

    /**
     * Positive while a derived avatar is current, negative once removed, {@code 0} when the row is gone.
     */
    int getAvatarRevision(Long id);

    int replaceAvatar(Long id, AvatarMeta meta, AuthSubject auth);

    int updateAvatarMeta(Long id, AvatarMeta meta, AuthSubject auth);

    int resetAvatar(Long id, AuthSubject auth);
}
