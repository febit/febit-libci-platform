/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.crypto;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.boot.config.CipherProps;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.crypto.WithCryptoKeyRef;

import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.Objects;

@Component
public class StaticStoredValueCipher implements StoredValueCipher {

    private final IvGenerator ivGenerator = new IvGenerator();
    private final Keyring keyring;

    public StaticStoredValueCipher(CipherProps props) {
        this.keyring = Keyring.from(props);
    }

    private static void requireSupportedAlg(String alg) throws CryptoException {
        if (!"AES_256_GCM".equals(alg)) {
            throw new CryptoException("Unsupported cipher alg: " + alg);
        }
    }

    private static byte[] decodeBase64(
            String value, CryptoKeyRef keyRef, String field
    ) throws CryptoException {
        try {
            return Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException e) {
            throw new CryptoException(
                    "Failed to decode cipher blob field '%s' for keyId=%s, version=%s"
                            .formatted(field, keyRef.id(), keyRef.version()), e
            );
        }
    }

    @Override
    public CipherPayload encrypt(byte[] plaintext, String keyId) throws CryptoException {
        Objects.requireNonNull(plaintext, "plaintext");
        Objects.requireNonNull(keyId, "keyId");

        var key = keyring.requireActive(keyId);
        requireSupportedAlg(key.alg());
        var iv = ivGenerator.nextIv();
        byte[] encrypted;
        try {
            encrypted = AesGcm.encrypt(key.key(), iv, plaintext);
        } catch (GeneralSecurityException e) {
            throw new CryptoException("Failed to encrypt with keyId=" + keyId, e);
        }
        return new CipherPayload(
                new CryptoKeyRef(keyId, key.version()),
                new CipherBlob(
                        Base64.getEncoder().encodeToString(iv),
                        Base64.getEncoder().encodeToString(encrypted)
                )
        );
    }

    @Override
    public byte[] decrypt(WithCryptoKeyRef holder, CipherBlob blob) throws CryptoException {
        Objects.requireNonNull(holder, "holder");

        var keyRef = holder.keyRef();
        if (keyRef == null) {
            throw new CryptoException("Cipher payload is missing key reference");
        }
        var entry = keyring.require(keyRef.id(), keyRef.version());
        requireSupportedAlg(entry.alg());
        if (blob == null || blob.iv() == null || blob.ct() == null) {
            throw new CryptoException("Cipher payload is missing blob");
        }
        var iv = decodeBase64(blob.iv(), keyRef, "iv");
        var ciphertext = decodeBase64(blob.ct(), keyRef, "ciphertext");
        try {
            return AesGcm.decrypt(entry.key(), iv, ciphertext);
        } catch (GeneralSecurityException e) {
            throw new CryptoException(
                    "Failed to decrypt with keyId=" + keyRef.id() + ", version=" + keyRef.version(), e
            );
        }
    }

}
