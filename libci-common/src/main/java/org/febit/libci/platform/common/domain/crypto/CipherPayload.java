/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.crypto;

public record CipherPayload(
        CryptoKeyRef keyRef,
        CipherBlob blob
) implements WithCryptoKeyRef {
}
