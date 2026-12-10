/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.crypto;

import org.febit.libci.platform.common.domain.common.PasswordCredential;
import org.febit.libci.platform.common.domain.common.PasswordPlainCredential;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.domain.crypto.WithCryptoKeyRef;
import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;

public interface StoredValueCipher {

    CipherPayload encrypt(byte[] plain, String keyId) throws CryptoException;

    default CipherPayload encryptUtf8(String plain, String keyId) throws CryptoException {
        return encrypt(plain.getBytes(StandardCharsets.UTF_8), keyId);
    }

    byte[] decrypt(WithCryptoKeyRef holder, CipherBlob blob) throws CryptoException;

    default String decryptUtf8(WithCryptoKeyRef holder, CipherBlob blob) throws CryptoException {
        return new String(decrypt(holder, blob), StandardCharsets.UTF_8);
    }

    @Nullable
    default PasswordPlainCredential decryptNullable(
            @Nullable PasswordCredential credential
    ) throws CryptoException {
        if (credential == null) {
            return null;
        }
        var plaintext = decryptUtf8(credential, credential.password());
        return new PasswordPlainCredential(credential.username(), SecretString.of(plaintext));
    }

}
