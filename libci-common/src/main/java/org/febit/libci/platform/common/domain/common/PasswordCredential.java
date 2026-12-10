/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.common;

import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.crypto.WithCryptoKeyRef;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

public record PasswordCredential(
        CryptoKeyRef keyRef,
        String username,
        CipherBlob password,
        @Nullable Instant issuedAt,
        @Nullable Instant expiresAt
) implements WithCryptoKeyRef {

    public PasswordCredential(CryptoKeyRef keyRef, String username, CipherBlob password) {
        this(keyRef, username, password, null, null);
    }
}
