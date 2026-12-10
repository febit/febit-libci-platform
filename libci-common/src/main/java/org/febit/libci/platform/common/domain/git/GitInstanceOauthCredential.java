/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git;

import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.crypto.WithCryptoKeyRef;

public record GitInstanceOauthCredential(
        CryptoKeyRef keyRef,
        String clientId,
        CipherBlob clientSecret
) implements WithCryptoKeyRef {
}
