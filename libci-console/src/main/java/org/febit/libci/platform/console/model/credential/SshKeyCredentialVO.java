/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.credential;

import org.febit.libci.platform.common.domain.common.SshKeyAlgorithm;

import org.jspecify.annotations.Nullable;

/**
 * Display-safe fields only: ciphertext must never be exposed here.
 */
@lombok.Getter
@lombok.Setter
public class SshKeyCredentialVO {

    @Nullable
    private SshKeyAlgorithm type;

    public static SshKeyCredentialVO of(@Nullable SshKeyAlgorithm type) {
        var vo = new SshKeyCredentialVO();
        vo.setType(type);
        return vo;
    }
}
