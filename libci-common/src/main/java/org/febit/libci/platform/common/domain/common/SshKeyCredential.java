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

public record SshKeyCredential(
        CryptoKeyRef keyRef,
        CipherBlob privateKey,
        @Nullable CipherBlob passphrase,
        @Nullable SshKeyAlgorithm type
) implements WithCryptoKeyRef {
}
