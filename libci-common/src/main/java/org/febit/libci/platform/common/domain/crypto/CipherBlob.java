/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.crypto;

import org.febit.libci.platform.common.security.SensitiveValue;

public record CipherBlob(
        String iv,
        String ct
) implements SensitiveValue {

    @Override
    public String toString() {
        return "CipherBlob[iv=<redacted>, ct=<redacted>]";
    }
}
