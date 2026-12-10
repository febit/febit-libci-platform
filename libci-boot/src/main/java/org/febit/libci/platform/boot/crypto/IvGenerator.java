/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.crypto;

import java.security.SecureRandom;

final class IvGenerator {
    private static final int IV_LENGTH_BYTES = 12;
    private final SecureRandom random = new SecureRandom();

    byte[] nextIv() {
        var iv = new byte[IV_LENGTH_BYTES];
        random.nextBytes(iv);
        return iv;
    }
}
